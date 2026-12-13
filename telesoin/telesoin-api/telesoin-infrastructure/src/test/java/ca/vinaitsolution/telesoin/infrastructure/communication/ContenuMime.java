package ca.vinaitsolution.telesoin.infrastructure.communication;

import jakarta.mail.BodyPart;
import jakarta.mail.MessagingException;
import jakarta.mail.Multipart;
import jakarta.mail.Part;
import java.io.IOException;

/** Le texte d'un message MIME, toutes parties confondues, pour qu'un essai lise ce que la personne recevra. */
final class ContenuMime {

    private ContenuMime() {
    }

    static String texte(Part partie) throws MessagingException, IOException {
        Object contenu = partie.getContent();
        if (contenu instanceof Multipart parties) {
            StringBuilder texte = new StringBuilder();
            for (int rang = 0; rang < parties.getCount(); rang++) {
                BodyPart sousPartie = parties.getBodyPart(rang);
                texte.append(texte(sousPartie)).append('\n');
            }
            return texte.toString();
        }
        return String.valueOf(contenu);
    }

    /** La partie de ce type MIME ({@code text/plain}, {@code text/html}), vide si aucune. */
    static String partie(Part partie, String type) throws MessagingException, IOException {
        Object contenu = partie.getContent();
        if (contenu instanceof Multipart parties) {
            StringBuilder texte = new StringBuilder();
            for (int rang = 0; rang < parties.getCount(); rang++) {
                texte.append(partie(parties.getBodyPart(rang), type));
            }
            return texte.toString();
        }
        return partie.isMimeType(type) ? String.valueOf(contenu) : "";
    }
}
