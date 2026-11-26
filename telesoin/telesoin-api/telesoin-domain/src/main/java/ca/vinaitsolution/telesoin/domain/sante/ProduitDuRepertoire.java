package ca.vinaitsolution.telesoin.domain.sante;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.Optional;

/**
 * Produit du répertoire des médicaments.
 *
 * <p>Référentiel <strong>importé</strong>, jamais interrogé en direct (décision AD-35) : une
 * autocomplétion qui dépendrait d'un service tiers rendrait la saisie impossible pendant une panne de
 * ce tiers — au moment précis où une infirmière consigne un traitement.
 *
 * <p>Il n'appartient à aucun établissement : c'est un référentiel public, identique pour tous les
 * locataires. C'est la seule donnée du dossier de santé dans ce cas, et l'exception est nommée
 * partout où elle apparaît.
 *
 * <p>Le champ {@code actif} reflète le répertoire, non le dossier : un produit retiré du répertoire
 * demeure lisible dans le dossier d'une personne qui le prend encore.
 */
public record ProduitDuRepertoire(String code, String denomination, String nomGenerique,
                                  String forme, String teneur, boolean actif) {

    public ProduitDuRepertoire {
        if (code == null || code.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.sante.produit-repertoire-porte-code",
                    "Un produit du répertoire porte un code.");
        }
        if (denomination == null || denomination.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.sante.produit-repertoire-porte-denomination",
                    "Un produit du répertoire porte une dénomination.");
        }
        code = code.strip();
        denomination = denomination.strip();
    }

    /**
     * Libellé présenté à la saisie : dénomination, teneur et forme réunies.
     *
     * <p>C'est la forme du socle existant ({@code produitTeneurFormeFr}), et elle est juste : deux
     * produits ne se distinguent souvent que par leur teneur, et proposer « Metoprolol » trois fois
     * dans une liste ferait choisir au hasard.
     */
    public String libelleComplet() {
        StringBuilder libelle = new StringBuilder(denomination);
        if (teneur != null && !teneur.isBlank()) {
            libelle.append(' ').append(teneur.strip());
        }
        if (forme != null && !forme.isBlank()) {
            libelle.append(", ").append(forme.strip());
        }
        return libelle.toString();
    }

    public Optional<String> nomGeneriqueEventuel() {
        return Optional.ofNullable(nomGenerique).filter(nom -> !nom.isBlank());
    }
}
