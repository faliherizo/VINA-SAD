package ca.vinaitsolution.telesoin.application.signature;

import ca.vinaitsolution.telesoin.domain.signature.Etape;
import ca.vinaitsolution.telesoin.domain.signature.EtatDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.Issue;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Ce que les écrans de la signature reçoivent (ADR-0041). */
public final class VuesDesSignatures {

    private VuesDesSignatures() {
    }

    /** Ce qu'une personne peut faire maintenant sur un document; un refus accompagne cosigner et approuver. */
    public enum Action {
        SIGNER, COSIGNER, APPROUVER
    }

    /**
     * Une règle : pour un document signé, celle qui a été figée à sa signature; sinon celle du jour.
     *
     * @param publication absente pour la règle figée d'un document, qui ne répète pas sa publication
     */
    public record VueRegle(int version, LocalDate enVigueurLe, boolean signatureRequise, VueRole cosignataire,
                           VueRole approbateur, VuePublication publication, String declinaison,
                           List<VueEtape> etapes) {
    }

    /** Le groupe d'une étape du circuit (ADR-0173) : {@code ROLE} ou {@code EQUIPE}, son code et son libellé. */
    public record VueGroupe(String nature, String code, String libelle) {
    }

    /** Une étape du circuit d'une règle, dans son ordre (ADR-0173). */
    public record VueEtape(int rang, Etape nature, VueGroupe groupe, int signaturesRequises) {
    }

    /** Où en est une étape du circuit d'un document. */
    public enum EtatDeLEtape {
        /** Toutes ses signatures sont données. */
        FAITE,
        /** C'est l'étape qui attend ses signatures. */
        OUVERTE,
        /** Elle s'ouvrira quand les précédentes seront faites. */
        A_VENIR,
        /** Un refus, ou une version plus récente du document, a interrompu le circuit avant elle. */
        INTERROMPUE
    }

    /** Une étape du circuit d'un document : ce qu'elle attend, ce qu'elle a reçu, et son état. */
    public record VueEtapeDuCircuit(int rang, Etape nature, VueGroupe groupe, int signaturesRequises, int obtenues,
                                    EtatDeLEtape etat) {
    }

    /**
     * Le circuit de signatures d'un document, étape par étape (addenda 1 Q25, ADR-0173).
     *
     * @param remplace une version plus récente du document existe : le circuit de celle-ci est interrompu
     */
    public record VueDuCircuit(List<VueEtapeDuCircuit> etapes, boolean remplace) {
    }

    public record VuePublication(String par, Instant le, String leLocal, String motif) {
    }

    public record VueRole(String code, String libelle) {
    }

    /** Un acte, l'instant donné aussi au calendrier et au fuseau de l'établissement. */
    public record VueActe(Etape etape, Issue issue, String identifiant, String nom, VueRole qualite,
                          String profession, Instant le, String leLocal, String motif, int rang) {
    }

    /**
     * L'état de signature d'un document.
     *
     * @param integre vrai si le contenu relu a toujours l'empreinte signée; absent avant la signature
     * @param signaturePersonnelle ce que l'établissement exige et la dernière signature personnelle de la personne
     *                             sur ce document (ADR-0126); absente si rien n'est exigé ni ouvert
     */
    public record VueDuDocument(String type, String libelleDuType, String document, String titre, String auteur,
                                EtatDeSignature etat, String empreinte, Boolean integre, VueRegle regle,
                                List<VueActe> actes, List<Action> actions, String fuseau,
                                VueDeLaSignaturePersonnelle signaturePersonnelle, VueDuCircuit circuit) {
    }

    /**
     * Un document qui attend de cette personne sa cosignature ou son approbation.
     *
     * @param role le groupe (rôle ou équipe) de l'étape ouverte
     * @param rang le rang de l'étape ouverte dans le circuit (ADR-0173)
     */
    public record VueATraiter(UUID usager, String nomDeLUsager, String type, String libelleDuType, String document,
                              String titre, String auteur, Instant signeLe, String signeLeLocal, Etape etape,
                              VueRole role, int rang) {
    }

    /**
     * Les versions de la règle générale d'un type de document, et celles de ses déclinaisons.
     *
     * @param declinaisons les déclinaisons du type (types de plan), chacune avec sa règle propre (ADR-0173)
     */
    public record VueDuType(String code, String libelle, VueRegle enVigueur, List<VueRegle> versions,
                            List<VueDeLaDeclinaison> declinaisons) {
    }

    /** Une déclinaison d'un type de document (un type de plan) et les versions de sa règle propre (ADR-0173). */
    public record VueDeLaDeclinaison(String code, String libelle, boolean active, VueRegle enVigueur,
                                     List<VueRegle> versions) {
    }

    /** La matrice des signatures de l'établissement, et les rôles et équipes qu'une étape peut nommer. */
    public record VueDesRegles(LocalDate aujourdHui, List<VueDuType> types, List<VueRole> roles,
                               List<VueRole> equipes) {
    }

    /**
     * Le sceau d'un acte accordé, vérifié contre l'empreinte du contenu relu (ADR-0093).
     *
     * @param fournisseur absent pour un acte consigné avant les sceaux électroniques
     * @param valide vrai seulement si le fournisseur atteste la signature intacte sur l'empreinte recalculée
     */
    public record VueDuSceau(Etape etape, String nom, String fournisseur, Instant scelleLe, String scelleLeLocal,
                             boolean horodate, boolean valide, String signataire, Instant horodatage,
                             String horodatageLocal, String niveau, VueDeLaPreuvePersonnelle personnelle) {
    }

    /**
     * La preuve d'un acte signé en personne chez le fournisseur (ADR-0126) : l'enveloppe, le niveau exigé, les méthodes
     * d'authentification attestées et leur instant, l'instant de la signature; absente pour un acte scellé directement.
     */
    public record VueDeLaPreuvePersonnelle(String fournisseur, String enveloppe, String niveau, List<String> methodes,
                                           Instant authentifieeA, String authentifieeALocal, Instant signeeLe,
                                           String signeeLeLocal) {
    }

    /**
     * La signature personnelle d'un document pour cette personne (ADR-0126) : si l'établissement l'exige, le niveau et
     * l'origine de l'interface du fournisseur; la dernière qu'elle a ouverte sur ce document, s'il y en a une.
     */
    public record VueDeLaSignaturePersonnelle(boolean exigee, String fournisseur, String niveau, String origine,
                                              VueDeLaSignatureOuverte derniere) {
    }

    /** Une signature personnelle ouverte, et son état. */
    public record VueDeLaSignatureOuverte(String enveloppe, Etape etape, String etat, Instant ouverteLe,
                                          String ouverteLeLocal) {
    }

    /** La session ouverte chez le fournisseur : l'adresse à intégrer, son origine et son échéance. */
    public record VueDeLaSession(String enveloppe, Etape etape, String adresse, String origine, Instant expireLe) {
    }

    /**
     * La vérification de la signature d'un document : l'empreinte figée à la signature, celle du contenu relu, et le
     * verdict de chaque sceau.
     */
    public record VueDeLaVerification(String empreinteSignee, String empreinteRecalculee, boolean contenuIntegre,
                                      List<VueDuSceau> sceaux, String fuseau) {
    }
}
