package ca.vinaitsolution.telesoin.domain.tenant;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * Un établissement inscrit au registre : le locataire de la plateforme.
 *
 * <p>Le code d'établissement était jusqu'ici un simple discriminant, porté par chaque table sans
 * exister nulle part comme objet. Cela suffisait tant que les établissements étaient créés par
 * migration ; cela ne suffit plus dès qu'on veut en inscrire un sans toucher au schéma, savoir
 * lesquels existent, ou en suspendre un.
 *
 * <p>Le code est <strong>immuable</strong>, et c'est la propriété qui compte : il est recopié dans
 * chaque ligne de chaque table. Le renommer supposerait de réécrire tout le dossier de tous les
 * usagers — autant dire qu'il ne se renomme pas. Le libellé, lui, change librement : il ne sert
 * qu'à l'affichage.
 *
 * <p>Son cycle de vie (DYN-SA-02) est un état, non un booléen : « suspendu » et « en clôture »
 * refusent tous deux les sessions, mais seul le second engage l'extraction et la destruction.
 */
public record Etablissement(IdentifiantEtablissement identifiant, String nom, EtatDuTenant etat,
                            Instant inscritA, String inscritPar) {

    public Etablissement {
        Objects.requireNonNull(identifiant, "L'identifiant de l'établissement est obligatoire.");
        if (nom == null || nom.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.tenant.etablissement-porte-nom-code-seul-reconnait-liste",
                    "Un établissement porte un nom : un code seul ne se reconnaît pas dans une liste.");
        }
        if (etat == null) {
            throw new RegleMetierViolee("refus.domaine.tenant.etablissement-etat-cycle-vie",
                    "Un établissement est dans un état de son cycle de vie.");
        }
        if (inscritA == null) {
            throw new RegleMetierViolee("refus.domaine.tenant.etablissement-porte-date-inscription",
                    "Un établissement porte sa date d'inscription.");
        }
        if (inscritPar == null || inscritPar.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.tenant.etablissement-porte-qui-inscrit-ouvrir-locataire-geste",
                    "Un établissement porte qui l'a inscrit : ouvrir un locataire n'est pas un geste anonyme.");
        }
        nom = nom.strip();
        inscritPar = inscritPar.strip();
    }

    /** Inscrit et ouvert aux sessions dès maintenant. */
    public static Etablissement inscrire(IdentifiantEtablissement identifiant, String nom,
                                         String inscritPar, Instant maintenant) {
        return new Etablissement(identifiant, nom, EtatDuTenant.ACTIF, maintenant, inscritPar);
    }

    /**
     * Inscrit en préparation : l'exploitation le configure (modules, premier administrateur) avant
     * que quiconque puisse s'y connecter.
     */
    public static Etablissement preparer(IdentifiantEtablissement identifiant, String nom,
                                         String inscritPar, Instant maintenant) {
        return new Etablissement(identifiant, nom, EtatDuTenant.EN_PREPARATION, maintenant, inscritPar);
    }

    /** Seul un établissement actif ouvre des sessions. */
    public boolean actif() {
        return etat == EtatDuTenant.ACTIF;
    }

    public Etablissement mettreEnService() {
        return passer(EtatDuTenant.EN_PREPARATION, EtatDuTenant.ACTIF, () -> new RegleMetierViolee(
                "refus.domaine.tenant.seul-etablissement-en-preparation-se-met-en-service",
                "Seul un établissement en préparation se met en service."));
    }

    /**
     * Suspend l'établissement.
     *
     * <p>Suspendre, non supprimer : les données demeurent, et c'est voulu. Un établissement qui
     * quitte la plateforme conserve des dossiers soumis à des délais de conservation légaux ;
     * effacer sa ligne les rendrait orphelins sans les effacer eux.
     */
    public Etablissement suspendre() {
        if (etat == EtatDuTenant.SUSPENDU) {
            throw new RegleMetierViolee("refus.domaine.tenant.etablissement-deja-suspendu",
                    "Cet établissement est déjà suspendu.");
        }
        return passer(EtatDuTenant.ACTIF, EtatDuTenant.SUSPENDU, () -> new RegleMetierViolee(
                "refus.domaine.tenant.seul-etablissement-actif-se-suspend", "Seul un établissement actif se suspend."));
    }

    public Etablissement reactiver() {
        if (etat == EtatDuTenant.ACTIF) {
            throw new RegleMetierViolee("refus.domaine.tenant.etablissement-deja-actif",
                    "Cet établissement est déjà actif.");
        }
        return passer(EtatDuTenant.SUSPENDU, EtatDuTenant.ACTIF, () -> new RegleMetierViolee(
                "refus.domaine.tenant.seul-etablissement-suspendu-se-reactive",
                "Seul un établissement suspendu se réactive."));
    }

    /** Fin du contrat : les sessions cessent, l'extraction et la destruction s'engagent. */
    public Etablissement engagerLaCloture() {
        if (etat != EtatDuTenant.ACTIF && etat != EtatDuTenant.SUSPENDU) {
            throw new RegleMetierViolee("refus.domaine.tenant.seul-etablissement-actif-suspendu-entre-cloture",
                    "Seul un établissement actif ou suspendu entre en clôture.");
        }
        return new Etablissement(identifiant, nom, EtatDuTenant.EN_CLOTURE, inscritA, inscritPar);
    }

    /** Final : un établissement clôturé ne revient pas; un nouveau contrat est une nouvelle inscription. */
    public Etablissement cloturer() {
        return passer(EtatDuTenant.EN_CLOTURE, EtatDuTenant.CLOTURE, () -> new RegleMetierViolee(
                "refus.domaine.tenant.seul-etablissement-en-cloture-se-cloture",
                "Seul un établissement en clôture se clôture."));
    }

    public Etablissement renommer(String nouveauNom) {
        if (etat == EtatDuTenant.CLOTURE) {
            throw new RegleMetierViolee("refus.domaine.tenant.etablissement-cloture-renomme-plus-nom-celui-archives",
                    "Un établissement clôturé ne se renomme plus : son nom est celui de ses archives.");
        }
        return new Etablissement(identifiant, nouveauNom, etat, inscritA, inscritPar);
    }

    private Etablissement passer(EtatDuTenant depuis, EtatDuTenant vers, Supplier<RegleMetierViolee> refus) {
        if (etat != depuis) {
            throw refus.get();
        }
        return new Etablissement(identifiant, nom, vers, inscritA, inscritPar);
    }
}
