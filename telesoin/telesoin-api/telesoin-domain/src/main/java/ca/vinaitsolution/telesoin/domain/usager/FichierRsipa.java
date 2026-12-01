package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * Un fichier exporté du RSIPA, reçu pour un essai à blanc ou un versement (addenda 1, Q13; ADR-0177) : son nom tel
 * que la personne l'a choisi, et ses octets. Il n'est jamais conservé — il nomme des usagers — : seule son empreinte
 * accompagne chaque évaluation versée, avec son nom.
 */
public record FichierRsipa(String nom, byte[] octets) {

    /** 2 Mio : cinq mille évaluations de quatre cents caractères. */
    public static final int TAILLE_MAXIMALE = 2 * 1024 * 1024;
    static final int NOM_MAXIMAL = 200;

    public FichierRsipa {
        nom = nom == null ? "" : nom.strip();
        if (nom.isEmpty() || nom.length() > NOM_MAXIMAL || TexteRsipa.aUnControle(nom)
                || TexteRsipa.commenceParUneFormule(nom)) {
            throw new RegleMetierViolee("refus.domaine.usager.rsipa-fichier-nomme",
                    "Le fichier porte un nom de 200 caractères au plus, sur une ligne.");
        }
        if (octets == null || octets.length == 0) {
            throw new RegleMetierViolee("refus.domaine.usager.rsipa-fichier-vide", "Le fichier est vide.");
        }
        if (octets.length > TAILLE_MAXIMALE) {
            throw new RegleMetierViolee("refus.domaine.usager.rsipa-fichier-trop-gros",
                    "Le fichier dépasse 2 Mio : scindez l'export du RSIPA en plusieurs fichiers.");
        }
        octets = octets.clone();
    }

    /** Une copie : le fichier reçu ne change pas sous ses lecteurs. */
    @Override
    public byte[] octets() {
        return octets.clone();
    }

    /** L'empreinte SHA-256 du fichier, qui le désigne sans le conserver. */
    public String empreinte() {
        return EmpreinteRsipa.de(octets);
    }
}
