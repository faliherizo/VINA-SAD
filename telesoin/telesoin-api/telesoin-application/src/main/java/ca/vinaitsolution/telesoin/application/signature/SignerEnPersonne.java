package ca.vinaitsolution.telesoin.application.signature;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.signature.VuesDesSignatures.VueDeLaSession;
import ca.vinaitsolution.telesoin.application.signature.VuesDesSignatures.VueDuDocument;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.signature.ActeDeSignatureEnConflit;
import ca.vinaitsolution.telesoin.domain.signature.DemandeDeSignaturePersonnelle;
import ca.vinaitsolution.telesoin.domain.signature.DepotSignaturesPersonnelles;
import ca.vinaitsolution.telesoin.domain.signature.DocumentSignable;
import ca.vinaitsolution.telesoin.domain.signature.DossierDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.EnveloppeDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.Etape;
import ca.vinaitsolution.telesoin.domain.signature.Intervenant;
import ca.vinaitsolution.telesoin.domain.signature.IssueDeSignaturePersonnelle;
import ca.vinaitsolution.telesoin.domain.signature.PreuveDAuthentification;
import ca.vinaitsolution.telesoin.domain.signature.SessionDeSignaturePersonnelle;
import ca.vinaitsolution.telesoin.domain.signature.SignataireAtteste;
import ca.vinaitsolution.telesoin.domain.signature.SignaturePersonnelleEnCours;
import java.util.Locale;

/**
 * Signer, cosigner ou approuver en personne chez le fournisseur de signature (critère 4.8, ADR-0126).
 *
 * <p>Quand l'établissement l'exige, l'acte ne se scelle plus directement : Télésoin ouvre une enveloppe en mode
 * « empreinte » au nom de la personne, qu'il atteste (sujet, méthodes d'authentification réellement franchies, instant
 * de sa dernière preuve), et l'écran affiche la session du fournisseur. Une fois signée, la conclusion relit l'état
 * chez le fournisseur — jamais l'avis du navigateur seul —, puis consigne l'acte, le sceau horodaté de l'empreinte et
 * la preuve d'un seul tenant. Les contrôles de l'acte (permission, portée, auteur, rôle, état) précèdent l'ouverture
 * et sont refaits à la conclusion.
 */
public class SignerEnPersonne {

    private final SignerLesDocuments signer;
    private final SignaturesPersonnelles personnelles;
    private final DepotSignaturesPersonnelles depot;
    private final ScellementDesSignatures scellement;
    private final PortesDesSignatures portes;

    public SignerEnPersonne(SignerLesDocuments signer, SignaturesPersonnelles personnelles,
                            DepotSignaturesPersonnelles depot, ScellementDesSignatures scellement,
                            PortesDesSignatures portes) {
        this.signer = signer;
        this.personnelles = personnelles;
        this.depot = depot;
        this.scellement = scellement;
        this.portes = portes;
    }

    /**
     * Ouvre la session du fournisseur pour l'étape que la personne peut accorder maintenant. La preuve
     * d'authentification est celle de sa session : le transport exige qu'elle soit fraîche et non consommée.
     */
    @Journalise(ActeJournalise.OUVRIR_UNE_SIGNATURE_PERSONNELLE)
    public VueDeLaSession ouvrir(ContexteAutorisation contexte, IdentifiantUsager usager,
                                 SignerLesDocuments.Designation designation, Etape etape,
                                 PreuveDAuthentification preuve, Locale langue) {
        ReglageDeSignaturePersonnelle reglage = personnelles.reglage(contexte.etablissement()).orElseThrow(
                () -> new ActeDeSignatureEnConflit("Cet établissement n'exige pas la signature personnelle : signez "
                        + "directement le document."));
        Intervenant moi = portes.qualites().de(contexte);
        DocumentSignable document = signer.preparer(contexte, usager, designation, etape, moi);
        String reference = portes.horodatage().nouvelIdentifiant().toString();
        SessionDeSignaturePersonnelle session = personnelles.de(reglage.fournisseur()).ouvrir(
                new DemandeDeSignaturePersonnelle(document.empreinte(), reference,
                        new SignataireAtteste(moi.identifiant(), moi.nom(), preuve), reglage.niveau(),
                        langue.getLanguage()));
        depot.ouvrir(SignaturePersonnelleEnCours.ouverte(session.enveloppe(), reglage.fournisseur(), document,
                new SignaturePersonnelleEnCours.Demande(document.reference(), etape, document.empreinte(),
                        moi.identifiant(), reglage.niveau(), preuve), portes.horodatage().maintenant()));
        return new VueDeLaSession(session.enveloppe().identifiant(), etape, session.adresse().toString(),
                reglage.origine(), session.expireLe());
    }

    /**
     * Consigne l'acte signé chez le fournisseur : son état est relu chez lui; signée, l'empreinte scellée doit être
     * celle qui a été demandée et celle du contenu relu. Autrement, rien n'est écrit et la personne le sait.
     */
    @Journalise(ActeJournalise.CONCLURE_UNE_SIGNATURE_PERSONNELLE)
    public VueDuDocument conclure(ContexteAutorisation contexte, IdentifiantUsager usager,
                                  SignerLesDocuments.Designation designation, EnveloppeDeSignature enveloppe) {
        SignaturePersonnelleEnCours ouverte = enAttente(contexte, designation, enveloppe);
        IssueDeSignaturePersonnelle issue = personnelles.de(ouverte.fournisseur())
                .issue(enveloppe, ouverte.demande().empreinte());
        IssueDeSignaturePersonnelle.SignatureRecueillie signature = issue.signature().orElseThrow(() -> {
            fermerSiClose(ouverte, issue.statut());
            return new ActeDeSignatureEnConflit("La signature personnelle n'est pas signée chez le fournisseur ("
                    + issue.statut().name().toLowerCase(Locale.ROOT) + ") : aucun acte n'est consigné.");
        });
        if (!signature.sceau().empreinte().equals(ouverte.demande().empreinte())) {
            throw new ActeDeSignatureEnConflit("Le fournisseur a scellé une autre empreinte que celle demandée.");
        }
        return signer.accorder(contexte, usager, designation, ouverte.demande().etape(), portes.qualites().de(contexte),
                (dossier, ecriture) -> consigner(ouverte, signature, dossier, ecriture));
    }

    /** Abandonne une signature personnelle que la personne n'a pas signée (fenêtre fermée, refus, échec). */
    @Journalise(ActeJournalise.ANNULER_UNE_SIGNATURE_PERSONNELLE)
    public void annuler(ContexteAutorisation contexte, IdentifiantUsager usager,
                        SignerLesDocuments.Designation designation, EnveloppeDeSignature enveloppe) {
        contexte.exigerPermission(SignerLesDocuments.CONSULTER, Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE);
        signer.lire(contexte, SignerLesDocuments.CONSULTER, usager, designation);
        SignaturePersonnelleEnCours ouverte = enAttente(contexte, designation, enveloppe);
        if (ouverte.etat() == SignaturePersonnelleEnCours.Etat.SIGNEE) {
            throw new ActeDeSignatureEnConflit("Cette signature est déjà faite chez le fournisseur : consignez-la.");
        }
        personnelles.de(ouverte.fournisseur()).annuler(enveloppe);
        depot.changer(ouverte.selon(IssueDeSignaturePersonnelle.Statut.ANNULEE, portes.horodatage().maintenant()));
    }

    private SignaturePersonnelleEnCours enAttente(ContexteAutorisation contexte,
                                                  SignerLesDocuments.Designation designation,
                                                  EnveloppeDeSignature enveloppe) {
        SignaturePersonnelleEnCours ouverte = depot.signature(contexte.etablissement(), enveloppe)
                .filter(trouvee -> trouvee.demande().reference().type().code().equals(designation.type())
                        && trouvee.demande().reference().identifiant().equals(designation.document()))
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.signature.signature-personnelle-introuvable",
                    "Signature personnelle introuvable pour ce document."));
        ouverte.exigerLaPersonne(contexte.identifiantUtilisateur());
        ouverte.exigerEnAttente();
        return ouverte;
    }

    private void fermerSiClose(SignaturePersonnelleEnCours ouverte, IssueDeSignaturePersonnelle.Statut statut) {
        SignaturePersonnelleEnCours selon = ouverte.selon(statut, portes.horodatage().maintenant());
        if (!selon.estEnAttente()) {
            depot.changer(selon);
        }
    }

    private void consigner(SignaturePersonnelleEnCours ouverte, IssueDeSignaturePersonnelle.SignatureRecueillie signature,
                           DossierDeSignature dossier, java.util.function.Consumer<DossierDeSignature> ecriture) {
        if (!dossier.document().empreinte().equals(ouverte.demande().empreinte())) {
            throw new ActeDeSignatureEnConflit("Le contenu a changé depuis l'ouverture de la signature : "
                    + "ouvrez-en une autre.");
        }
        scellement.consignerEnPersonne(dossier, ecriture, signature.sceau(), ouverte.preuve(signature),
                () -> depot.changer(ouverte.conclue(portes.horodatage().maintenant())));
    }
}
