package ca.vinaitsolution.telesoin.application.sante;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import ca.vinaitsolution.telesoin.domain.sante.AdministrationDeMedicament;
import ca.vinaitsolution.telesoin.domain.sante.HistoriqueDesAdministrations;
import ca.vinaitsolution.telesoin.domain.sante.HistoriqueDesObservations;
import ca.vinaitsolution.telesoin.domain.sante.LigneDeMedication;
import ca.vinaitsolution.telesoin.domain.sante.ObservationDeLaMedication;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Les administrations et le suivi infirmier de la médication dans la chronologie du dossier (ADR-0042, ADR-0176), sous
 * la rubrique « Médication » : l'écran les date avec le reste, et l'export complet du dossier (ADR-0130) les emporte
 * toutes, corrigées comprises — un addendum ne fait pas disparaître ce qu'il corrige. Droits déjà vérifiés par
 * l'appelant.
 *
 * <p>Il s'ajoute aux volets des modules facultatifs qu'il reçoit, sans les remplacer.
 */
public class SuiviDeLaMedicationALaChronologie implements VoletsFacultatifsDeLaChronologie {

    private static final ConsulterLaChronologie.Nature NATURE = ConsulterLaChronologie.Nature.MEDICATION;
    private static final Map<String, String> TITRES = Map.of("PREVUE", "Prise prévue", "DONNEE",
            "Administration donnée", "NON_DONNEE", "Administration non donnée");

    private final LectureDuSuiviDeLaMedication lecture;
    private final SourcesDuSuiviDeLaMedication sources;
    private final VoletsFacultatifsDeLaChronologie autres;

    public SuiviDeLaMedicationALaChronologie(SourcesDuSuiviDeLaMedication sources,
                                             VoletsFacultatifsDeLaChronologie autres) {
        this.lecture = new LectureDuSuiviDeLaMedication(sources);
        this.sources = sources;
        this.autres = autres;
    }

    @Override
    public List<ConsulterLaChronologie.Entree> recentes(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return reunir(autres.recentes(contexte, usager), contexte, usager);
    }

    @Override
    public List<ConsulterLaChronologie.Entree> toutes(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return reunir(autres.toutes(contexte, usager), contexte, usager);
    }

    private List<ConsulterLaChronologie.Entree> reunir(List<ConsulterLaChronologie.Entree> recues,
                                                       ContexteAutorisation contexte, IdentifiantUsager usager) {
        Map<UUID, LigneDeMedication> profil = lecture.profil(contexte, usager);
        Function<IdentifiantValeur, ValeurDeReferentiel> adhesions = sources.referentiels()
                .resolveur(contexte.etablissement(), ObservationDeLaMedication.REFERENTIEL_DE_L_ADHESION);
        List<ConsulterLaChronologie.Entree> entrees = new ArrayList<>(recues);
        lecture.administrations(contexte, usager).lignes().forEach(ligne -> entrees.add(entree(ligne, profil)));
        lecture.observations(contexte, usager).lignes()
                .forEach(ligne -> entrees.add(entree(ligne, profil, adhesions)));
        return List.copyOf(entrees);
    }

    private static ConsulterLaChronologie.Entree entree(HistoriqueDesAdministrations.Ligne ligne,
                                                        Map<UUID, LigneDeMedication> profil) {
        AdministrationDeMedicament administration = ligne.administration();
        AdministrationDeMedicament.Geste geste = administration.geste();
        String detail = Stream.of(geste.dose(), geste.motif()).flatMap(java.util.Optional::stream)
                .collect(Collectors.joining(" — "));
        return new ConsulterLaChronologie.Entree(administration.identifiant().toString(), NATURE, NATURE.libelle(),
                "%s — %s".formatted(TITRES.get(geste.issue().name()),
                        LectureDuSuiviDeLaMedication.denomination(profil, administration.visee().medicament())),
                corrigee(detail, ligne.etat() == HistoriqueDesAdministrations.Etat.CORRIGEE),
                administration.moment(), administration.consignation().le(), administration.consignation().par());
    }

    private static ConsulterLaChronologie.Entree entree(HistoriqueDesObservations.Ligne ligne,
                                                        Map<UUID, LigneDeMedication> profil,
                                                        Function<IdentifiantValeur, ValeurDeReferentiel> adhesions) {
        ObservationDeLaMedication observation = ligne.observation();
        ObservationDeLaMedication.Constat constat = observation.constat();
        String sujet = observation.sujet().medicament()
                .map(medicament -> LectureDuSuiviDeLaMedication.denomination(profil, medicament))
                .orElse("médication");
        String detail = Stream.of(java.util.Optional.of(adhesions.apply(constat.adhesion()).libelles().francais()),
                        constat.effetsSecondaires(), constat.reaction(), constat.intervention())
                .flatMap(java.util.Optional::stream).collect(Collectors.joining(" — "));
        return new ConsulterLaChronologie.Entree(observation.identifiant().toString(), NATURE, NATURE.libelle(),
                "Suivi de la médication — " + sujet, corrigee(detail, ligne.estCorrigee()), constat.observeeA(),
                observation.consignation().le(), observation.consignation().par());
    }

    private static String corrigee(String detail, boolean estCorrigee) {
        return estCorrigee ? detail + " (corrigé par addendum)" : detail;
    }
}
