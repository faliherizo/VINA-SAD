package ca.vinaitsolution.telesoin.domain.chronologie;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.regex.Pattern;

/**
 * L'archive produite par l'export d'un dossier (critère 3.8, ADR-0054) : son nom de fichier, ses octets et
 * l'empreinte SHA-256 de l'ensemble, que la personne peut noter pour vérifier plus tard l'archive reçue.
 *
 * <p>Une classe, non un enregistrement : un tableau d'octets n'a pas d'égalité de valeur, et l'archive se
 * copie à l'entrée comme à la sortie pour que personne ne la modifie après le calcul de son empreinte.
 */
public final class PaquetDuDossier {

    private static final Pattern SHA_256 = Pattern.compile("[0-9a-f]{64}");

    private final String nomDeFichier;
    private final byte[] octets;
    private final String empreinte;

    public PaquetDuDossier(String nomDeFichier, byte[] octets, String empreinte) {
        if (nomDeFichier == null || nomDeFichier.isBlank() || octets == null || octets.length == 0
                || empreinte == null || !SHA_256.matcher(empreinte).matches()) {
            throw new RegleMetierViolee("Une archive de dossier a un nom, un contenu et une empreinte SHA-256.");
        }
        this.nomDeFichier = nomDeFichier;
        this.octets = octets.clone();
        this.empreinte = empreinte;
    }

    public String nomDeFichier() {
        return nomDeFichier;
    }

    public byte[] octets() {
        return octets.clone();
    }

    public String empreinte() {
        return empreinte;
    }
}
