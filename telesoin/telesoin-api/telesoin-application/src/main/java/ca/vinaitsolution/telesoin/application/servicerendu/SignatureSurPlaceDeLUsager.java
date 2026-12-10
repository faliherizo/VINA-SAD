package ca.vinaitsolution.telesoin.application.servicerendu;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.servicerendu.DemandeDeSignatureSurPlace;
import ca.vinaitsolution.telesoin.domain.servicerendu.ModeDeConfirmation;
import ca.vinaitsolution.telesoin.domain.servicerendu.QualiteDuSignataire;
import ca.vinaitsolution.telesoin.domain.servicerendu.SceauDeLaPreuve;
import ca.vinaitsolution.telesoin.domain.servicerendu.SessionDeSignatureSurPlace;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Faire signer l'usager, ou son représentant légal, <strong>sur place</strong>, dans une session intégrée du
 * fournisseur de signature (critère 7.6, ADR-0209) — la confirmation du service qui suit est celle de l'ADR-0103.
 *
 * <p>L'ouverture passe par les contrôles de la confirmation (occurrence, mécanisme « signature de l'usager » offert et
 * permis, intervenant assigné, service pas encore confirmé, constat valide), compose le récapitulatif que la
 * confirmation signera, et n'en confie au fournisseur que l'empreinte, avec le nom déclaré du signataire, la personne
 * représentée et l'intervenant présent, dont Télésoin atteste l'authentification. Rien n'est écrit dans Télésoin :
 * l'enveloppe du fournisseur porte l'empreinte, et c'est elle que la confirmation relit. L'annulation n'abandonne
 * qu'une enveloppe qui porte l'empreinte de la même confirmation.
 */
public class SignatureSurPlaceDeLUsager {

    private final AccesAuxServicesRendus acces;
    private final PreparationDeLaConfirmation preparation;
    private final OutilsDesPreuves outils;

    public SignatureSurPlaceDeLUsager(SourcesDesServicesRendus sources, OutilsDesPreuves outils) {
        this.acces = new AccesAuxServicesRendus(sources);
        this.preparation = new PreparationDeLaConfirmation(acces, MecanismesDeConfirmation.livres(outils),
                new ConstatsSaisis(acces));
        this.outils = outils;
    }

    /**
     * L'intervenant présent, tel que sa session l'a authentifié.
     *
     * @param authentifieLe l'instant de sa dernière preuve d'identité
     * @param methodes      les méthodes réellement franchies ({@code amr}) : {@code pwd}, {@code otp}
     * @param langue        la langue de l'interface du signataire (fr, en)
     */
    public record PresenceDeLIntervenant(Instant authentifieLe, Set<String> methodes, String langue) {

        public PresenceDeLIntervenant {
            Objects.requireNonNull(authentifieLe, "authentifieLe");
            methodes = Set.copyOf(Objects.requireNonNullElse(methodes, Set.of()));
            langue = Objects.requireNonNullElse(langue, "fr");
        }
    }

    /** La session du fournisseur à intégrer à l'écran : l'enveloppe, l'adresse, l'origine et l'échéance. */
    public record VueSessionSurPlace(String enveloppe, String adresse, String origine, Instant expireLe) {
    }

    /** Ouvre la session du fournisseur dans laquelle l'usager, ou son représentant, signera cette confirmation. */
    @Journalise(ActeJournalise.OUVRIR_UNE_SIGNATURE_SUR_PLACE)
    public VueSessionSurPlace ouvrir(ContexteAutorisation contexte, String occurrence, CommandeConstat commande,
                                     PresenceDeLIntervenant presence) {
        Signature signature = signature(contexte, occurrence, commande);
        SessionDeSignatureSurPlace session = outils.surPlace().ouvrir(new DemandeDeSignatureSurPlace(
                contexte.etablissement(), signature.empreinte(), acces.nouvelIdentifiant().toString(),
                signature.signataire(), new DemandeDeSignatureSurPlace.Accompagnant(contexte.identifiantUtilisateur(),
                presence.authentifieLe(), presence.methodes()), presence.langue()));
        return new VueSessionSurPlace(session.enveloppe(), session.adresse(), session.origine(), session.expireLe());
    }

    /**
     * Abandonne l'enveloppe que l'usager n'a pas signée (fenêtre fermée, refus) : la confirmation transmise doit être
     * celle qu'on lui faisait signer.
     */
    @Journalise(ActeJournalise.ANNULER_UNE_SIGNATURE_SUR_PLACE)
    public void annuler(ContexteAutorisation contexte, String occurrence, String enveloppe, CommandeConstat commande) {
        Signature signature = signature(contexte, occurrence, commande);
        outils.surPlace().annuler(contexte.etablissement(), enveloppe, signature.empreinte());
    }

    /** Ce qui part chez le fournisseur : l'empreinte du récapitulatif et le signataire déclaré. */
    private record Signature(String empreinte, DemandeDeSignatureSurPlace.Signataire signataire) {
    }

    private Signature signature(ContexteAutorisation contexte, String occurrence, CommandeConstat commande) {
        if (commande == null || commande.mode() != ModeDeConfirmation.SIGNATURE_DE_L_USAGER) {
            throw new RegleMetierViolee("refus.application.servicerendu.signature-sur-place-confirme-par-signature",
                    "Une signature sur place confirme le service par la signature de l'usager.");
        }
        DemandeDePreuve demande = preparation.preparer(contexte, occurrence, commande);
        CommandePreuve.SignatureRecueillie recueillie = SignatureDeLUsagerRecueillie.recueillie(demande);
        QualiteDuSignataire qualite = SignatureDeLUsagerRecueillie.qualite(recueillie.qualite());
        String recapitulatif = SignatureDeLUsagerRecueillie.recapitulatifSurPlace(demande, recueillie, qualite,
                outils.surPlace());
        Optional<String> represente = qualite == QualiteDuSignataire.REPRESENTANT
                ? Optional.ofNullable(LectureDesServicesRendus.pour(acces, contexte, List.of(demande.prevue()))
                .usager(demande.prevue())) : Optional.empty();
        return new Signature(SceauDeLaPreuve.empreinteDe(recapitulatif),
                new DemandeDeSignatureSurPlace.Signataire(recueillie.signataire(), qualite, represente));
    }
}
