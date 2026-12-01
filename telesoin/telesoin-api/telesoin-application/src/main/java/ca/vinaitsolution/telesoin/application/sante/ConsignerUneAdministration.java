package ca.vinaitsolution.telesoin.application.sante;

import ca.vinaitsolution.telesoin.application.exercice.ReglesDeConsignation;
import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.exercice.NatureDeConsignation;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.partage.UsagerInscrit;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.sante.AdministrationDeMedicament;
import ca.vinaitsolution.telesoin.domain.sante.HistoriqueDesAdministrations;
import ca.vinaitsolution.telesoin.domain.sante.IssueDAdministration;
import ca.vinaitsolution.telesoin.domain.sante.LigneDeMedication;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Consigner l'administration d'un médicament du profil (addenda 1, Q40; critère 4.1; ADR-0176) : une prise prévue, une
 * prise donnée — dose, voie, heure —, une prise non donnée et son motif, ou l'addendum qui en corrige une.
 *
 * <p><strong>Acte délégué.</strong> Consigner une prise donnée ou non donnée, ou son addendum, exige qu'un champ
 * d'exercice reconnu à l'intervenant ouvre la règle de l'établissement pour <em>cette voie</em>
 * ({@link NatureDeConsignation#ADMINISTRATION_DE_MEDICAMENT}); sinon le refus est typé
 * ({@code ChampDExerciceNonAutorise}, 403). Aucune profession n'est lue ici : la liste des actes délégués et des champs
 * qui les reçoivent est une donnée de l'établissement. Sans règle, la permission seule décide, comme pour le profil.
 *
 * <p>Hors de portée, par construction : la validation, la préparation et la distribution pharmaceutiques (Q40).
 */
public class ConsignerUneAdministration {

    static final String CONSIGNER = "dossier-sante.dossier.consigner";

    private final SourcesDuSuiviDeLaMedication sources;
    private final LectureDuSuiviDeLaMedication lecture;
    private final ReglesDeConsignation regles;
    private final Clock horloge;
    private final Supplier<UUID> identifiants;

    /** L'horloge et les identifiants sont injectés pour des essais déterministes. */
    public ConsignerUneAdministration(SourcesDuSuiviDeLaMedication sources, ReglesDeConsignation regles,
                                      Clock horloge, Supplier<UUID> identifiants) {
        this.sources = sources;
        this.lecture = new LectureDuSuiviDeLaMedication(sources);
        this.regles = regles;
        this.horloge = horloge;
        this.identifiants = identifiants;
    }

    /**
     * Une administration à consigner.
     *
     * @param medicament la ligne du profil médicamenteux
     * @param voie       la voie; celle de la ligne si absente
     * @param realise    la prise prévue que cette administration documente, facultative
     * @param correction l'administration corrigée et le motif, pour un addendum
     */
    public record CommandeAdministration(UUID medicament, IssueDAdministration issue, Instant prevueA,
                                         Instant administreeA, String dose, UUID voie, String motif, UUID realise,
                                         Correction correction) {
    }

    /** L'administration qu'un addendum corrige, et pourquoi. */
    public record Correction(UUID corrige, String motif) {
    }

    @Journalise(ActeJournalise.CONSIGNER_UNE_ADMINISTRATION)
    public VueDuSuiviDeLaMedication consigner(ContexteAutorisation contexte, IdentifiantUsager usager,
                                              CommandeAdministration commande) {
        contexte.exigerPermission(CONSIGNER, Role.ROLE_TS_INTERVENANT);
        UsagerInscrit inscrit = sources.portee().exigerLEcriture(contexte, CONSIGNER, usager);
        if (commande == null) {
            throw new RegleMetierViolee("refus.application.sante.inscrivez-l-administration",
                    "Inscrivez l'administration : le médicament, l'issue, la dose, la voie et l'heure.");
        }
        LigneDeMedication ligne = lecture.exigerLeMedicament(contexte, usager, commande.medicament());
        IdentifiantValeur voie = voie(contexte, ligne, commande.voie());
        if (commande.issue() != null && commande.issue().estUnActe()) {
            regles.exigerOuverte(contexte, NatureDeConsignation.ADMINISTRATION_DE_MEDICAMENT,
                    voie.valeur().toString());
        }
        AdministrationDeMedicament administration = administration(contexte, inscrit, ligne, voie, commande);
        exigerLesLiens(contexte, usager, administration, ligne);
        sources.administrations().consigner(administration);
        return lecture.vue(contexte, usager);
    }

    private AdministrationDeMedicament administration(ContexteAutorisation contexte, UsagerInscrit inscrit,
                                                      LigneDeMedication ligne, IdentifiantValeur voie,
                                                      CommandeAdministration commande) {
        Optional<Correction> correction = Optional.ofNullable(commande.correction());
        return new AdministrationDeMedicament(identifiants.get(),
                new AdministrationDeMedicament.Visee(inscrit.usager(), inscrit.etablissement(), ligne.identifiant()),
                new AdministrationDeMedicament.Geste(commande.issue(), Optional.ofNullable(commande.prevueA()),
                        Optional.ofNullable(commande.administreeA()), Optional.ofNullable(commande.dose()), voie,
                        Optional.ofNullable(commande.motif())),
                new AdministrationDeMedicament.Consignation(contexte.identifiantUtilisateur(), horloge.instant()),
                Optional.ofNullable(commande.realise()),
                LectureDuSuiviDeLaMedication.addendum(correction.map(Correction::corrige).orElse(null),
                        correction.map(Correction::motif).orElse(null)));
    }

    /**
     * Les liens de l'administration aux autres, vérifiés sur le dossier : la prise prévue qu'elle documente est encore à
     * faire, l'administration qu'elle corrige l'est une seule fois. Un médicament arrêté ne s'administre plus; une
     * administration passée se corrige encore.
     */
    private void exigerLesLiens(ContexteAutorisation contexte, IdentifiantUsager usager,
                                AdministrationDeMedicament administration, LigneDeMedication ligne) {
        HistoriqueDesAdministrations historique = lecture.administrations(contexte, usager);
        administration.realise().map(historique::exigerRealisable).ifPresent(administration::exigerQuElleRealise);
        administration.addendum().map(addendum -> historique.exigerCorrigeable(addendum.corrige()))
                .ifPresent(administration::exigerQuIlCorrige);
        if (administration.addendum().isEmpty() && !ligne.estActive()) {
            throw new RegleMetierViolee("refus.application.sante.medicament-arrete-ne-s-administre-plus",
                    "Ce médicament est arrêté au profil : il ne s'administre plus.");
        }
    }

    private IdentifiantValeur voie(ContexteAutorisation contexte, LigneDeMedication ligne, UUID voie) {
        if (voie == null) {
            return ligne.voie();
        }
        return sources.referentiels().exigerActive(contexte.etablissement(), LigneDeMedication.REFERENTIEL_DE_LA_VOIE,
                voie).id();
    }
}
