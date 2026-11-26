package ca.vinaitsolution.telesoin.application.signature;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.signature.VuesDesSignatures.Action;
import ca.vinaitsolution.telesoin.application.signature.VuesDesSignatures.VueDeLaSignatureOuverte;
import ca.vinaitsolution.telesoin.application.signature.VuesDesSignatures.VueDeLaSignaturePersonnelle;
import ca.vinaitsolution.telesoin.application.signature.VuesDesSignatures.VueDeLaVerification;
import ca.vinaitsolution.telesoin.application.signature.VuesDesSignatures.VueDuSceau;
import ca.vinaitsolution.telesoin.application.signature.VuesDesSignatures.VueDuDocument;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.signature.ActeDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.ActeDeSignatureEnConflit;
import ca.vinaitsolution.telesoin.domain.signature.DocumentSignable;
import ca.vinaitsolution.telesoin.domain.signature.DossierDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.Etape;
import ca.vinaitsolution.telesoin.domain.signature.EtatDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.Intervenant;
import ca.vinaitsolution.telesoin.domain.signature.RegleDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.PreuveDeSignaturePersonnelle;
import ca.vinaitsolution.telesoin.domain.signature.SceauElectronique;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Signer, cosigner, approuver ou refuser un document clinique, et lire où en est sa signature (critère 4.8
 * du Devis, ADR-0041).
 *
 * <p>Chaque geste exige sa permission, l'usager dans l'établissement et à la portée d'équipe de la personne
 * (FONC-T01), puis le document relu par sa source. Le domaine décide du reste : seul l'auteur signe; une
 * autre personne, du rôle exigé, cosigne puis approuve; un refus se motive. La réauthentification qui
 * précède chaque acte est exigée par le transport (ADR-0025, ADR-0041), avant que la requête n'arrive ici.
 */
public class SignerLesDocuments {

    static final String CONSULTER = "dossier-sante.signatures.consulter";
    static final String SIGNER = "dossier-sante.signatures.signer";
    static final String COSIGNER = "dossier-sante.signatures.cosigner";
    static final String APPROUVER = "dossier-sante.signatures.approuver";

    private final PortesDesSignatures portes;
    private final ScellementDesSignatures scellement;

    public SignerLesDocuments(PortesDesSignatures portes, ScellementDesSignatures scellement) {
        this.portes = portes;
        this.scellement = scellement;
    }

    /** Un document que la personne désigne : son type et son identifiant. */
    public record Designation(String type, String document) {
    }

    @Journalise(ActeJournalise.CONSULTER_LES_SIGNATURES)
    public VueDuDocument consulter(ContexteAutorisation contexte, IdentifiantUsager usager, Designation designation) {
        contexte.exigerPermission(CONSULTER, Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE);
        DocumentSignable document = lire(contexte, CONSULTER, usager, designation);
        return vue(contexte, document, dossier(contexte, document));
    }

    @Journalise(ActeJournalise.SIGNER_UN_DOCUMENT)
    public VueDuDocument signer(ContexteAutorisation contexte, IdentifiantUsager usager, Designation designation) {
        return accorder(contexte, usager, designation, Etape.SIGNATURE, portes.qualites().de(contexte),
                scellement::consigner);
    }

    @Journalise(ActeJournalise.COSIGNER_UN_DOCUMENT)
    public VueDuDocument cosigner(ContexteAutorisation contexte, IdentifiantUsager usager, Designation designation) {
        return accorder(contexte, usager, designation, Etape.COSIGNATURE, portes.qualites().de(contexte),
                scellement::consigner);
    }

    @Journalise(ActeJournalise.APPROUVER_UN_DOCUMENT)
    public VueDuDocument approuver(ContexteAutorisation contexte, IdentifiantUsager usager, Designation designation) {
        return accorder(contexte, usager, designation, Etape.APPROBATION, portes.qualites().de(contexte),
                scellement::consigner);
    }

    /** Comment un acte accordé s'écrit : scellé directement (ADR-0093), ou avec la preuve d'une signature personnelle. */
    @FunctionalInterface
    interface Consignation {
        void consigner(DossierDeSignature dossier, Consumer<DossierDeSignature> ecriture);
    }

    /**
     * Le document que cette personne peut signer, cosigner ou approuver maintenant : mêmes contrôles que l'acte —
     * permission, usager, portée, état du dossier, auteur, rôle exigé —, sans rien écrire (ADR-0126 : ouvrir une
     * signature personnelle n'a de sens que si l'acte pourra être consigné).
     */
    DocumentSignable preparer(ContexteAutorisation contexte, IdentifiantUsager usager, Designation designation,
                              Etape etape, Intervenant moi) {
        DocumentSignable document = lire(contexte, exigerLaPermission(contexte, etape), usager, designation);
        acte(contexte, document, etape, moi);
        return document;
    }

    /**
     * Accorde l'étape et la consigne comme dit; rend l'état du document. La personne est lue par l'appelant
     * journalisé, qui la passe (la lecture de sa qualité reste ainsi rattachée à un acte au journal).
     */
    VueDuDocument accorder(ContexteAutorisation contexte, IdentifiantUsager usager, Designation designation, Etape etape,
                           Intervenant moi, Consignation consignation) {
        DocumentSignable document = lire(contexte, exigerLaPermission(contexte, etape), usager, designation);
        DossierDeSignature accorde = acte(contexte, document, etape, moi);
        consignation.consigner(accorde, etape == Etape.SIGNATURE ? portes.dossiers()::ouvrir
                : portes.dossiers()::consigner);
        return vue(contexte, document, Optional.of(accorde));
    }

    private static String exigerLaPermission(ContexteAutorisation contexte, Etape etape) {
        return switch (etape) {
            case SIGNATURE -> {
                contexte.exigerPermission(SIGNER, Role.ROLE_TS_INTERVENANT);
                yield SIGNER;
            }
            case COSIGNATURE -> {
                contexte.exigerPermission(COSIGNER, Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE);
                yield COSIGNER;
            }
            case APPROBATION -> {
                contexte.exigerPermission(APPROUVER, Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE);
                yield APPROUVER;
            }
        };
    }

    /** Le dossier une fois l'étape accordée par cette personne; le domaine refuse ce qui ne se peut pas. */
    private DossierDeSignature acte(ContexteAutorisation contexte, DocumentSignable document, Etape etape,
                                    Intervenant moi) {
        if (etape == Etape.SIGNATURE) {
            if (dossier(contexte, document).isPresent()) {
                throw new ActeDeSignatureEnConflit("Ce document est déjà signé : il ne se modifie plus et ne se signe "
                        + "pas deux fois; une correction s'y ajoute.");
            }
            return DossierDeSignature.signer(portes.horodatage().nouvelIdentifiant(), document,
                    DossierDeSignature.RegleAppliquee.de(regleDuJour(contexte, document)), moi,
                    portes.horodatage().maintenant(), portes.horodatage().nouvelIdentifiant());
        }
        DossierDeSignature signe = signe(contexte, document);
        return etape == Etape.COSIGNATURE
                ? signe.cosigner(moi, document.empreinte(), portes.horodatage().maintenant(),
                        portes.horodatage().nouvelIdentifiant())
                : signe.approuver(moi, document.empreinte(), portes.horodatage().maintenant(),
                        portes.horodatage().nouvelIdentifiant());
    }

    /** Refuse la cosignature ou l'approbation attendue, motif à l'appui. */
    @Journalise(ActeJournalise.REFUSER_UNE_SIGNATURE)
    public VueDuDocument refuser(ContexteAutorisation contexte, IdentifiantUsager usager, Designation designation,
                                 Etape etape, String motif) {
        String permission = etape == Etape.APPROBATION ? APPROUVER : COSIGNER;
        contexte.exigerPermission(permission, Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE);
        DocumentSignable document = lire(contexte, permission, usager, designation);
        DossierDeSignature refuse = signe(contexte, document).refuser(etape, portes.qualites().de(contexte),
                document.empreinte(), portes.horodatage().maintenant(), portes.horodatage().nouvelIdentifiant(), motif);
        portes.dossiers().consigner(refuse);
        return vue(contexte, document, Optional.of(refuse));
    }

    /**
     * Vérifie la signature d'un document (critère 4.8, ADR-0093) : l'empreinte du contenu relu est recalculée, puis
     * chaque sceau est vérifié contre elle par le fournisseur qui l'a apposé. Un contenu modifié rend chaque sceau
     * invalide; un acte consigné avant les sceaux est dit sans sceau, jamais valide par défaut.
     */
    @Journalise(ActeJournalise.VERIFIER_UNE_SIGNATURE)
    public VueDeLaVerification verifier(ContexteAutorisation contexte, IdentifiantUsager usager,
                                        Designation designation) {
        contexte.exigerPermission(CONSULTER, Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE);
        DocumentSignable document = lire(contexte, CONSULTER, usager, designation);
        DossierDeSignature signe = signe(contexte, document);
        Map<UUID, SceauElectronique> sceaux = scellement.sceaux(contexte.etablissement(),
                signe.document().identifiant());
        Map<UUID, PreuveDeSignaturePersonnelle> preuves = scellement.preuves(contexte.etablissement(),
                signe.document().identifiant());
        LectureDesSignatures lecture = new LectureDesSignatures(List.of(), portes.fuseau(contexte.etablissement()));
        List<VueDuSceau> verifies = signe.actes().stream().filter(ActeDeSignature::estAccordee)
                .map(acte -> lecture.sceau(acte, Optional.ofNullable(sceaux.get(acte.identifiant())).map(
                        sceau -> new LectureDesSignatures.Verifie(sceau, scellement.verifier(document.empreinte(),
                                sceau))), Optional.ofNullable(preuves.get(acte.identifiant()))))
                .toList();
        return new VueDeLaVerification(signe.document().empreinte().hex(), document.empreinte().hex(),
                signe.estIntegre(document.empreinte()), verifies, lecture.fuseau());
    }

    DocumentSignable lire(ContexteAutorisation contexte, String permission, IdentifiantUsager usager,
                                  Designation designation) {
        SourceDeDocuments source = portes.sources().source(designation.type());
        portes.exigerLUsager(contexte, permission, usager);
        Optional<DocumentSignable> document = source.document(contexte, usager, designation.document());
        if (document.isEmpty()) {
            throw new RessourceIntrouvable("Document introuvable pour cet usager.");
        }
        return document.get();
    }

    private Optional<DossierDeSignature> dossier(ContexteAutorisation contexte, DocumentSignable document) {
        return portes.dossiers().dossier(contexte.etablissement(), document.reference());
    }

    private Optional<RegleDeSignature> regleDuJour(ContexteAutorisation contexte, DocumentSignable document) {
        return portes.regles().regles(contexte.etablissement(), document.reference().type())
                .enVigueurLe(portes.aujourdHui(contexte.etablissement()));
    }

    private DossierDeSignature signe(ContexteAutorisation contexte, DocumentSignable document) {
        return dossier(contexte, document).orElseThrow(() -> new ActeDeSignatureEnConflit(
                "Ce document n'est pas encore signé par son auteur : rien ne peut s'y ajouter."));
    }

    private VueDuDocument vue(ContexteAutorisation contexte, DocumentSignable document,
                              Optional<DossierDeSignature> dossier) {
        LectureDesSignatures lecture = new LectureDesSignatures(portes.qualites().roles(contexte.etablissement()),
                portes.fuseau(contexte.etablissement()));
        Intervenant moi = portes.qualites().de(contexte);
        String libelleDuType = portes.sources().source(document.reference().type()).libelle();
        if (dossier.isEmpty()) {
            Optional<RegleDeSignature> regle = regleDuJour(contexte, document);
            EtatDeSignature etat = EtatDeSignature.avantSignature(
                    DossierDeSignature.RegleAppliquee.de(regle).exigences());
            boolean peutSigner = moi.identifiant().equals(document.auteur())
                    && contexte.possedePermission(SIGNER, Role.ROLE_TS_INTERVENANT);
            return new VueDuDocument(document.reference().type().code(), libelleDuType,
                    document.reference().identifiant(), document.titre(), document.auteur(), etat, null, null,
                    regle.map(lecture::regle).orElse(null), List.of(),
                    peutSigner ? List.of(Action.SIGNER) : List.of(), lecture.fuseau(),
                    personnelle(contexte, document, lecture));
        }
        DossierDeSignature signe = dossier.get();
        return new VueDuDocument(document.reference().type().code(), libelleDuType,
                document.reference().identifiant(), signe.document().titre(), document.auteur(), signe.etat(),
                signe.document().empreinte().hex(), signe.estIntegre(document.empreinte()),
                lecture.regle(signe.regle()), signe.actes().stream().map(lecture::acte).toList(),
                actions(contexte, signe, moi), lecture.fuseau(), personnelle(contexte, document, lecture));
    }

    /**
     * Ce que l'établissement exige de la signature personnelle, et la dernière que cette personne a ouverte sur ce
     * document (ADR-0126) : l'écran y lit s'il ouvre la session du fournisseur, et s'il reste une signature à consigner.
     */
    private VueDeLaSignaturePersonnelle personnelle(ContexteAutorisation contexte, DocumentSignable document,
                                                    LectureDesSignatures lecture) {
        VueDeLaSignatureOuverte derniere = scellement.derniere(contexte.etablissement(), document.reference(),
                contexte.identifiantUtilisateur()).map(ouverte -> new VueDeLaSignatureOuverte(
                ouverte.enveloppe().identifiant(), ouverte.demande().etape(), ouverte.etat().name(), ouverte.ouverteLe(),
                lecture.local(ouverte.ouverteLe()))).orElse(null);
        return scellement.personnelle(contexte.etablissement())
                .map(reglage -> new VueDeLaSignaturePersonnelle(true, reglage.fournisseur(), reglage.niveau().code(),
                        reglage.origine(), derniere))
                .orElseGet(() -> derniere == null ? null
                        : new VueDeLaSignaturePersonnelle(false, null, null, null, derniere));
    }

    private static List<Action> actions(ContexteAutorisation contexte, DossierDeSignature dossier, Intervenant moi) {
        List<Action> actions = new ArrayList<>();
        Optional<Etape> ouverte = dossier.etapeOuverteA(moi);
        if (ouverte.filter(Etape.COSIGNATURE::equals).isPresent()
                && contexte.possedePermission(COSIGNER, Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE)) {
            actions.add(Action.COSIGNER);
        }
        if (ouverte.filter(Etape.APPROBATION::equals).isPresent()
                && contexte.possedePermission(APPROUVER, Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE)) {
            actions.add(Action.APPROUVER);
        }
        return List.copyOf(actions);
    }
}
