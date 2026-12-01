package ca.vinaitsolution.telesoin.domain.chronologie;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.regex.Pattern;

/**
 * L'archive produite par l'export d'un dossier (critère 3.8, ADR-0054) : son nom de fichier, son contenu et
 * l'empreinte SHA-256 de l'ensemble, que la personne peut noter pour vérifier plus tard l'archive reçue.
 *
 * <p><strong>Contenu en mémoire ou ailleurs</strong> (ADR-0130). Un dossier complet porte ses pièces jointes : son
 * archive peut dépasser ce qu'un tableau d'octets tient raisonnablement. Le producteur l'écrit alors dans un
 * {@link Contenu} qu'il gère — un fichier temporaire chiffré — et la réponse le relit en flux; le paquet se libère
 * une fois remis. Un paquet construit sur des octets les copie à l'entrée comme à la sortie, pour que personne ne les
 * modifie après le calcul de son empreinte.
 */
public final class PaquetDuDossier {

    private static final Pattern SHA_256 = Pattern.compile("[0-9a-f]{64}");

    /** Les octets d'une archive, là où le producteur les a écrits. */
    public interface Contenu {

        /** La taille, en octets. */
        long taille();

        /** Un flux neuf sur le contenu, du premier octet au dernier. */
        InputStream ouvrir() throws IOException;

        /** Rend ce que le contenu occupe; il ne se relit plus ensuite. */
        void liberer();
    }

    private final String nomDeFichier;
    private final Contenu contenu;
    private final String empreinte;

    public PaquetDuDossier(String nomDeFichier, byte[] octets, String empreinte) {
        this(nomDeFichier, octets == null ? null : new EnMemoire(octets.clone()), empreinte);
    }

    public PaquetDuDossier(String nomDeFichier, Contenu contenu, String empreinte) {
        if (nomDeFichier == null || nomDeFichier.isBlank() || contenu == null || contenu.taille() == 0
                || empreinte == null || !SHA_256.matcher(empreinte).matches()) {
            throw new RegleMetierViolee("refus.domaine.chronologie.archive-dossier-nom-contenu-empreinte-sha-256",
                    "Une archive de dossier a un nom, un contenu et une empreinte SHA-256.");
        }
        this.nomDeFichier = nomDeFichier;
        this.contenu = contenu;
        this.empreinte = empreinte;
    }

    public String nomDeFichier() {
        return nomDeFichier;
    }

    /** Le contenu entier en mémoire : pour un paquet qui y tient (Bundle d'un dossier au paquet de l'établissement). */
    public byte[] octets() {
        try (InputStream flux = contenu.ouvrir()) {
            return flux.readAllBytes();
        } catch (IOException echec) {
            throw new UncheckedIOException("Archive du dossier illisible.", echec);
        }
    }

    public long taille() {
        return contenu.taille();
    }

    /** Un flux sur l'archive, à fermer par qui l'ouvre. */
    public InputStream ouvrir() throws IOException {
        return contenu.ouvrir();
    }

    /** Rend ce que l'archive occupe, une fois remise. */
    public void liberer() {
        contenu.liberer();
    }

    public String empreinte() {
        return empreinte;
    }

    private record EnMemoire(byte[] octets) implements Contenu {

        @Override
        public long taille() {
            return octets.length;
        }

        @Override
        public InputStream ouvrir() {
            return new ByteArrayInputStream(octets);
        }

        @Override
        public void liberer() {
            // Rien à rendre : le ramasse-miettes s'en charge.
        }
    }
}
