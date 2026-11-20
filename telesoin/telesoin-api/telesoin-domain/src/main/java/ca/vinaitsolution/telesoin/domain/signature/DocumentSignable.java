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
 */
public record DocumentSignable(Reference reference, IdentifiantEtablissement etablissement, IdentifiantUsager usager,
                               String auteur, String titre, String contenuCanonique) {

    static final int LONGUEUR_DU_TITRE = 300;

    /** Le type et l'identifiant du document, tels qu'une adresse les nomme. */
    public record Reference(TypeDeDocument type, String identifiant) {

        public Reference {
            Objects.requireNonNull(type, "type de document");
            if (identifiant == null || identifiant.isBlank() || identifiant.length() > 80) {
                throw new RegleMetierViolee("Un document se désigne par un identifiant de 1 à 80 caractères.");
            }
        }
    }

    public DocumentSignable {
        Objects.requireNonNull(reference, "référence");
        if (etablissement == null || usager == null) {
            throw new RegleMetierViolee("Un document clinique porte son établissement et son usager.");
        }
        if (auteur == null || auteur.isBlank()) {
            throw new RegleMetierViolee("Un document clinique porte son auteur.");
        }
        titre = titre == null || titre.isBlank() ? reference.identifiant() : titre.strip();
        titre = titre.length() > LONGUEUR_DU_TITRE ? titre.substring(0, LONGUEUR_DU_TITRE) : titre;
    }

    /** L'empreinte du contenu tel qu'il se lit maintenant. */
    public EmpreinteDuContenu empreinte() {
        return EmpreinteDuContenu.de(contenuCanonique);
    }
}
