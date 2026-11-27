package ca.vinaitsolution.telesoin.application.partenaire;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Ce que les écrans du répertoire, du suivi des mandats et du portail partenaire reçoivent (ADR-0047). */
public final class VuesDesPartenaires {

    private VuesDesPartenaires() {
    }

    /** Une valeur nommée : référentiel, territoire, équipe ou partenaire. */
    public record VueChoix(String identifiant, String libelle) {
    }

    public record VueResponsable(String nom, String fonction, String telephone, String courriel) {
    }

    public record VueFiche(String nom, VueChoix type, String adresse, String telephone, String courriel,
                           List<VueChoix> territoires, List<VueChoix> services, Integer capacite,
                           List<VueResponsable> responsables, String statut, String libelleStatut, String motif) {
    }

    public record VueVersion(int numero, String auteur, Instant inscriteLe, VueFiche fiche) {
    }

    public record VueEntente(String identifiant, String reference, List<VueChoix> services, LocalDate debut,
                             LocalDate fin, boolean enVigueur, String inscritePar, Instant inscriteLe) {
    }

    public record VueCompte(String identifiant, String compte, String rattachePar, Instant rattacheLe,
                            boolean actif, String retirePar, Instant retireLe, String motifDuRetrait) {
    }

    /**
     * Un partenaire au répertoire.
     *
     * @param recoitDesOrientations vrai s'il est actif et que son type ouvre le portail
     * @param servicesCouverts      les services qu'une entente en vigueur aujourd'hui couvre
     * @param mandatsEnCours        le nombre de mandats en cours, à rapprocher de la capacité déclarée
     */
    public record VuePartenaire(String identifiant, VueFiche fiche, boolean recoitDesOrientations,
                                List<VueChoix> servicesCouverts, int mandatsEnCours, boolean capaciteAtteinte) {
    }

    public record VueDetailDuPartenaire(VuePartenaire partenaire, List<VueVersion> versions,
                                        List<VueEntente> ententes, List<VueCompte> comptes) {
    }

    public record VueMessage(String auteur, String cote, Instant ecritLe, String texte) {
    }

    public record VueSignalement(String identifiant, VueChoix nature, String description, String signalePar,
                                 Instant signaleLe, String prisEnChargePar, Instant prisEnChargeLe, String suite) {
    }

    /**
     * Un mandat confié à un partenaire. Quand l'usager n'admet plus le partage avec les partenaires, le nom,
     * l'objet, les messages et les signalements sont retenus : seul le fait du mandat reste lisible.
     */
    public record VueMandat(String identifiant, VueChoix partenaire, String nomUsager, String demande,
                            String objet, VueChoix service, VueChoix equipe, String acceptePar, Instant confieLe,
                            Instant echeance, boolean enCours, String terminePar, Instant termineLe,
                            String motifDeFin, boolean partageAdmis, List<VueMessage> messages,
                            List<VueSignalement> signalements) {
    }

    public record VueCommentaire(String auteur, Instant ecritLe, String texte) {
    }

    /** Une orientation adressée au partenaire, avec ce qu'il lui faut pour décider. */
    public record VueOrientationRecue(String identifiant, String nomUsager, VueChoix service, String objet,
                                      String motif, Instant proposeeLe, Instant echeance, String statut,
                                      String libelleStatut, String motifDeReponse, boolean partageAdmis,
                                      List<VueCommentaire> commentaires) {
    }

    public record VueAvis(String nature, String libelle, boolean actionRequise, Instant le, UUID reference) {
    }

    /**
     * Le portail d'un partenaire : les fonctions que son type ouvre (ADR-0141), ses avis, les demandes qui lui sont
     * orientées et ses mandats.
     *
     * @param fonctions les noms des fonctions du portail ouvertes au type ({@code FonctionDuPortail})
     */
    public record VuePortail(VueChoix partenaire, List<String> fonctions, List<VueAvis> avis,
                             List<VueOrientationRecue> orientations, List<VueMandat> mandats,
                             List<VueChoix> naturesDeSignalement) {
    }
}
