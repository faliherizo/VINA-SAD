package ca.vinaitsolution.telesoin.domain.tenant;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.Objects;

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
 */
public record Etablissement(IdentifiantEtablissement identifiant, String nom, boolean actif,
                            Instant inscritA, String inscritPar) {

    public Etablissement {
        Objects.requireNonNull(identifiant, "L'identifiant de l'établissement est obligatoire.");
        if (nom == null || nom.isBlank()) {
            throw new RegleMetierViolee(
                    "Un établissement porte un nom : un code seul ne se reconnaît pas dans une liste.");
        }
        if (inscritA == null) {
            throw new RegleMetierViolee("Un établissement porte sa date d'inscription.");
        }
        if (inscritPar == null || inscritPar.isBlank()) {
            throw new RegleMetierViolee(
                    "Un établissement porte qui l'a inscrit : ouvrir un locataire n'est pas un geste anonyme.");
        }
        nom = nom.strip();
        inscritPar = inscritPar.strip();
    }

    public static Etablissement inscrire(IdentifiantEtablissement identifiant, String nom,
                                         String inscritPar, Instant maintenant) {
        return new Etablissement(identifiant, nom, true, maintenant, inscritPar);
    }

    /**
     * Suspend l'établissement.
     *
     * <p>Suspendre, non supprimer : les données demeurent, et c'est voulu. Un établissement qui
     * quitte la plateforme conserve des dossiers soumis à des délais de conservation légaux ;
     * effacer sa ligne les rendrait orphelins sans les effacer eux.
     */
    public Etablissement suspendre() {
        if (!actif) {
            throw new RegleMetierViolee("Cet établissement est déjà suspendu.");
        }
        return new Etablissement(identifiant, nom, false, inscritA, inscritPar);
    }

    public Etablissement reactiver() {
        if (actif) {
            throw new RegleMetierViolee("Cet établissement est déjà actif.");
        }
        return new Etablissement(identifiant, nom, true, inscritA, inscritPar);
    }

    public Etablissement renommer(String nouveauNom) {
        return new Etablissement(identifiant, nouveauNom, actif, inscritA, inscritPar);
    }
}
