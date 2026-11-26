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
                           VueRole approbateur, VuePublication publication) {
    }

    public record VuePublication(String par, Instant le, String leLocal, String motif) {
    }

    public record VueRole(String code, String libelle) {
    }

    /** Un acte, l'instant donné aussi au calendrier et au fuseau de l'établissement. */
    public record VueActe(Etape etape, Issue issue, String identifiant, String nom, VueRole qualite,
                          String profession, Instant le, String leLocal, String motif) {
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
                                VueDeLaSignaturePersonnelle signaturePersonnelle) {
    }

    /** Un document qui attend de cette personne sa cosignature ou son approbation. */
    public record VueATraiter(UUID usager, String nomDeLUsager, String type, String libelleDuType, String document,
                              String titre, String auteur, Instant signeLe, String signeLeLocal, Etape etape,
                              VueRole role) {
    }

    /** Les versions de la règle d'un type de document. */
    public record VueDuType(String code, String libelle, VueRegle enVigueur, List<VueRegle> versions) {
    }

    /** Les règles de l'établissement, et les rôles qu'une règle peut exiger. */
    public record VueDesRegles(LocalDate aujourdHui, List<VueDuType> types, List<VueRole> roles) {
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
