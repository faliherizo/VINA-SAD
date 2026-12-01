package ca.vinaitsolution.telesoin.application.sante;

import ca.vinaitsolution.telesoin.application.organisation.VueChoix;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import ca.vinaitsolution.telesoin.domain.sante.AddendumDeCorrection;
import ca.vinaitsolution.telesoin.domain.sante.AdministrationDeMedicament;
import ca.vinaitsolution.telesoin.domain.sante.HistoriqueDesAdministrations;
import ca.vinaitsolution.telesoin.domain.sante.HistoriqueDesObservations;
import ca.vinaitsolution.telesoin.domain.sante.LigneDeMedication;
import ca.vinaitsolution.telesoin.domain.sante.ObservationDeLaMedication;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * La lecture commune aux cas d'utilisation de la médication en SAD (ADR-0176), droits déjà vérifiés par l'appelant :
 * chacun rend au demandeur la vue de ce qu'il vient de lire ou d'écrire, sans laisser une seconde trace au journal.
 */
final class LectureDuSuiviDeLaMedication {

    private final SourcesDuSuiviDeLaMedication sources;

    LectureDuSuiviDeLaMedication(SourcesDuSuiviDeLaMedication sources) {
        this.sources = sources;
    }

    /** Les médicaments du profil de l'usager, par identifiant. */
    Map<UUID, LigneDeMedication> profil(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return sources.medication().duDossier(contexte, usager).stream()
                .collect(Collectors.toMap(LigneDeMedication::identifiant, Function.identity()));
    }

    /**
     * Le médicament du profil de l'usager.
     *
     * @throws RegleMetierViolee     si aucun n'est choisi
     * @throws RessourceIntrouvable si ce médicament n'est pas au profil de cet usager
     */
    LigneDeMedication exigerLeMedicament(ContexteAutorisation contexte, IdentifiantUsager usager, UUID medicament) {
        if (medicament == null) {
            throw new RegleMetierViolee("refus.application.sante.choisissez-le-medicament-du-profil",
                    "Choisissez le médicament du profil.");
        }
        return Optional.ofNullable(profil(contexte, usager).get(medicament))
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.sante.medicament-hors-du-profil",
                        "Ce médicament n'est pas au profil de cet usager."));
    }

    HistoriqueDesAdministrations administrations(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return HistoriqueDesAdministrations.de(sources.administrations().duDossier(contexte, usager));
    }

    HistoriqueDesObservations observations(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return HistoriqueDesObservations.de(sources.observations().duDossier(contexte, usager));
    }

    /** L'addendum saisi, s'il y en a un. */
    static Optional<AddendumDeCorrection> addendum(UUID corrige, String motif) {
        if (corrige == null) {
            return Optional.empty();
        }
        return Optional.of(new AddendumDeCorrection(corrige, motif));
    }

    VueDuSuiviDeLaMedication vue(ContexteAutorisation contexte, IdentifiantUsager usager) {
        Map<UUID, LigneDeMedication> profil = profil(contexte, usager);
        Function<IdentifiantValeur, ValeurDeReferentiel> voies = sources.referentiels()
                .resolveur(contexte.etablissement(), LigneDeMedication.REFERENTIEL_DE_LA_VOIE);
        Function<IdentifiantValeur, ValeurDeReferentiel> adhesions = sources.referentiels()
                .resolveur(contexte.etablissement(), ObservationDeLaMedication.REFERENTIEL_DE_L_ADHESION);
        return new VueDuSuiviDeLaMedication(usager.toString(),
                profil.values().stream().sorted(Comparator.comparing(LigneDeMedication::estActive).reversed()
                                .thenComparing(LigneDeMedication::denominationSaisie))
                        .map(ligne -> new VueDuSuiviDeLaMedication.VueMedicament(ligne.identifiant().toString(),
                                ligne.denominationSaisie(), ligne.posologie(), VueChoix.de(voies.apply(ligne.voie())),
                                ligne.estActive()))
                        .toList(),
                actives(contexte, LigneDeMedication.REFERENTIEL_DE_LA_VOIE).stream().map(VueChoix::de).toList(),
                actives(contexte, ObservationDeLaMedication.REFERENTIEL_DE_L_ADHESION).stream()
                        .map(valeur -> new VueDuSuiviDeLaMedication.VueAdhesion(valeur.id().valeur().toString(),
                                valeur.code(), valeur.libelles().francais(),
                                valeur.attributVrai(ObservationDeLaMedication.EST_UN_ECART)))
                        .toList(),
                administrations(contexte, usager).lignes().stream()
                        .map(ligne -> vue(ligne, profil, voies)).toList(),
                observations(contexte, usager).lignes().stream()
                        .map(ligne -> vue(ligne, profil, adhesions)).toList());
    }

    private List<ValeurDeReferentiel> actives(ContexteAutorisation contexte, String type) {
        return sources.referentiels().referentiel(contexte.etablissement(), type).proposees(Optional.empty());
    }

    static String denomination(Map<UUID, LigneDeMedication> profil, UUID medicament) {
        return Optional.ofNullable(profil.get(medicament)).map(LigneDeMedication::denominationSaisie).orElse(null);
    }

    private static VueDuSuiviDeLaMedication.VueAdministration vue(HistoriqueDesAdministrations.Ligne ligne,
                                                                   Map<UUID, LigneDeMedication> profil,
                                                                   Function<IdentifiantValeur, ValeurDeReferentiel> voies) {
        AdministrationDeMedicament administration = ligne.administration();
        AdministrationDeMedicament.Geste geste = administration.geste();
        UUID medicament = administration.visee().medicament();
        return new VueDuSuiviDeLaMedication.VueAdministration(administration.identifiant().toString(),
                medicament.toString(), denomination(profil, medicament), geste.issue(), ligne.etat(),
                geste.prevueA().orElse(null), geste.administreeA().orElse(null), geste.dose().orElse(null),
                VueChoix.de(voies.apply(geste.voie())), geste.motif().orElse(null),
                administration.realise().map(UUID::toString).orElse(null),
                ligne.realiseePar().map(UUID::toString).orElse(null),
                administration.addendum().map(addendum -> addendum.corrige().toString()).orElse(null),
                administration.addendum().map(AddendumDeCorrection::motif).orElse(null),
                ligne.corrigeePar().map(UUID::toString).orElse(null), administration.consignation().par(),
                administration.consignation().le());
    }

    private static VueDuSuiviDeLaMedication.VueObservation vue(HistoriqueDesObservations.Ligne ligne,
                                                                Map<UUID, LigneDeMedication> profil,
                                                                Function<IdentifiantValeur, ValeurDeReferentiel> adhesions) {
        ObservationDeLaMedication observation = ligne.observation();
        ObservationDeLaMedication.Constat constat = observation.constat();
        ValeurDeReferentiel adhesion = adhesions.apply(constat.adhesion());
        return new VueDuSuiviDeLaMedication.VueObservation(observation.identifiant().toString(),
                observation.sujet().medicament().map(UUID::toString).orElse(null),
                observation.sujet().medicament().map(medicament -> denomination(profil, medicament)).orElse(null),
                constat.observeeA(), VueChoix.de(adhesion),
                adhesion.attributVrai(ObservationDeLaMedication.EST_UN_ECART) || constat.signaleUnEffet(),
                constat.effetsSecondaires().orElse(null), constat.reaction().orElse(null),
                constat.intervention().orElse(null),
                observation.suites().allergie().map(UUID::toString).orElse(null),
                observation.suites().tache().map(UUID::toString).orElse(null),
                observation.addendum().map(addendum -> addendum.corrige().toString()).orElse(null),
                observation.addendum().map(AddendumDeCorrection::motif).orElse(null),
                ligne.corrigeePar().map(UUID::toString).orElse(null), observation.consignation().par(),
                observation.consignation().le());
    }
}
