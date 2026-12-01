package ca.vinaitsolution.telesoin.domain.signature;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.Objects;

/**
 * Ce qu'une source rend d'un document clinique pour qu'il se signe : à qui il appartient, qui l'a
 * établi, son titre, et son contenu sous une forme canonique — la même suite de caractères chaque
 * fois que le même contenu est relu (ADR-0041).
 *
 * @param auteur           identifiant du compte qui a établi le document : lui seul le signe
 * @param contenuCanonique forme stable du contenu, dont l'empreinte lie la signature
 * @param declinaison      la déclinaison du type (le type de plan d'une version de plan) qui choisit la règle
 *                         propre, s'il y en a une en vigueur (ADR-0173)
 * @param estRemplace      une version plus récente du même document existe : son circuit est interrompu, et c'est
 *                         la nouvelle version qui se signe, depuis le début du circuit (ADR-0173)
 */
public record DocumentSignable(Reference reference, IdentifiantEtablissement etablissement, IdentifiantUsager usager,
                               String auteur, String titre, String contenuCanonique, Declinaison declinaison,
                               boolean estRemplace) {

    static final int LONGUEUR_DU_TITRE = 300;

    /** Le type et l'identifiant du document, tels qu'une adresse les nomme. */
    public record Reference(TypeDeDocument type, String identifiant) {

        public Reference {
            Objects.requireNonNull(type, "type de document");
            if (identifiant == null || identifiant.isBlank() || identifiant.length() > 80) {
                throw new RegleMetierViolee("refus.domaine.signature.document-designe-identifiant-1-80-caracteres",
                        "Un document se désigne par un identifiant de 1 à 80 caractères.");
            }
        }
    }

    /** Un document sans déclinaison ni version plus récente : fiche de formulaire, note d'intervention. */
    public DocumentSignable(Reference reference, IdentifiantEtablissement etablissement, IdentifiantUsager usager,
                            String auteur, String titre, String contenuCanonique) {
        this(reference, etablissement, usager, auteur, titre, contenuCanonique, Declinaison.GENERALE, false);
    }

    public DocumentSignable {
        Objects.requireNonNull(reference, "référence");
        declinaison = Objects.requireNonNullElse(declinaison, Declinaison.GENERALE);
        if (etablissement == null || usager == null) {
            throw new RegleMetierViolee("refus.domaine.signature.document-clinique-porte-etablissement-usager",
                    "Un document clinique porte son établissement et son usager.");
        }
        if (auteur == null || auteur.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.signature.document-clinique-porte-auteur",
                    "Un document clinique porte son auteur.");
        }
        titre = titre == null || titre.isBlank() ? reference.identifiant() : titre.strip();
        titre = titre.length() > LONGUEUR_DU_TITRE ? titre.substring(0, LONGUEUR_DU_TITRE) : titre;
    }

    /** L'empreinte du contenu tel qu'il se lit maintenant. */
    public EmpreinteDuContenu empreinte() {
        return EmpreinteDuContenu.de(contenuCanonique);
    }
}
