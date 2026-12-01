package ca.vinaitsolution.telesoin.domain.conservation;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Le paquet d'archive scellé d'un dossier (Devis 16.19, ADR-0092) : l'export du dossier (ZIP ou FHIR R4,
 * ADR-0088), chiffré en OpenPGP pour la clé du destinataire s'il y en a une (ADR-0083), déposé à l'entrepôt de
 * documents. Son empreinte SHA-256 est prise sur les octets tels qu'ils seront remis — chiffrés s'ils le sont :
 * c'est elle qui se revérifie à chaque relecture, et que l'organisme compare au versement.
 *
 * @param identifiant  identifiant du paquet à l'entrepôt
 * @param nomDuFichier nom sous lequel le paquet se télécharge, sans nom ni NAM de l'usager
 * @param format       format de l'export ({@code ARCHIVE} ou {@code FHIR_R4})
 * @param taille       octets du paquet remis
 * @param empreinte    SHA-256 en hexadécimal minuscule des octets remis
 * @param chiffrePour  empreinte de la clé OpenPGP du destinataire, si le paquet est chiffré
 */
public record PaquetScelle(UUID identifiant, String nomDuFichier, String format, long taille, String empreinte,
                           Optional<String> chiffrePour) {

    private static final Pattern SHA_256 = Pattern.compile("[0-9a-f]{64}");

    public PaquetScelle {
        if (identifiant == null || nomDuFichier == null || nomDuFichier.isBlank() || format == null
                || format.isBlank() || chiffrePour == null) {
            throw new RegleMetierViolee("refus.domaine.conservation.paquet-archive-porte-identifiant-nom-fichier-format",
                    "Un paquet d'archive porte son identifiant, son nom de fichier et son format.");
        }
        if (taille <= 0 || empreinte == null || !SHA_256.matcher(empreinte).matches()) {
            throw new RegleMetierViolee("refus.domaine.conservation.paquet-archive-jamais-vide-porte-empreinte-sha",
                    "Un paquet d'archive n'est jamais vide et porte l'empreinte SHA-256 de ses "
                    + "octets.");
        }
    }

    public boolean estChiffre() {
        return chiffrePour.isPresent();
    }
}
