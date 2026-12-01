package ca.vinaitsolution.telesoin.domain.tournee;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.signature.EmpreinteDuContenu;
import java.time.Instant;
import java.util.regex.Pattern;

/**
 * La signature qu'un intervenant appose sur l'appareil, hors ligne, à une note d'intervention (addenda 1, Q24;
 * critères 6.8, 6.9 et 4.8 du Devis, ADR-0171).
 *
 * <p>Elle tient en trois éléments, figés par l'appareil à l'instant où la personne signe : <strong>qui</strong>
 * signe (le compte de la session ouverte sur l'appareil), <strong>quand</strong> l'appareil dit qu'elle a signé, et
 * l'<strong>empreinte</strong> SHA-256 du contenu signé, ces deux premiers éléments compris (voir
 * {@link NoteSigneeHorsLigne#contenuCanonique()}). L'instant est celui de l'horloge de l'appareil : il est
 * <em>déclaré</em>, jamais tenu pour sûr; le serveur le borne et garde à côté son propre instant de réception.
 *
 * @param signataire compte qui a signé, tel que le paquet de tournée le nommait
 * @param signeeA    instant de la signature selon l'horloge de l'appareil
 * @param empreinte  empreinte SHA-256 du contenu canonique de la note signée
 */
public record SignatureHorsLigne(String signataire, Instant signeeA, EmpreinteDuContenu empreinte) {

    /** La longueur d'un identifiant de compte (compte_utilisateur.identifiant). */
    static final int SIGNATAIRE_MAXIMAL = 128;

    private static final Pattern HEXADECIMAL = Pattern.compile("[0-9a-f]{64}");

    public SignatureHorsLigne {
        if (signataire == null || signataire.isBlank() || signataire.length() > SIGNATAIRE_MAXIMAL
                || signeeA == null || empreinte == null) {
            throw incomplete();
        }
    }

    /**
     * La signature telle que l'appareil la transmet; une empreinte qui n'est pas 64 chiffres hexadécimaux
     * minuscules est refusée sous sa clé, avant d'être comparée à quoi que ce soit.
     */
    public static SignatureHorsLigne de(String signataire, Instant signeeA, String empreinte) {
        if (empreinte == null || !HEXADECIMAL.matcher(empreinte).matches()) {
            throw new RegleMetierViolee("refus.domaine.tournee.empreinte-de-signature-mal-formee",
                    "L'empreinte d'une note signée hors ligne compte 64 chiffres hexadécimaux minuscules.");
        }
        return new SignatureHorsLigne(signataire, signeeA, new EmpreinteDuContenu(empreinte));
    }

    private static RegleMetierViolee incomplete() {
        return new RegleMetierViolee("refus.domaine.tournee.signature-hors-ligne-incomplete",
                "Une note signée hors ligne nomme son signataire, l'instant de la signature et l'empreinte de son "
                        + "contenu.");
    }
}
