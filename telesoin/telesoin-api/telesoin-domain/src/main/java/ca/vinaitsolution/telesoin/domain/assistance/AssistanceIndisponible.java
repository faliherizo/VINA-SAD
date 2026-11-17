package ca.vinaitsolution.telesoin.domain.assistance;

/**
 * L'assistant n'a pas pu répondre.
 *
 * <p>Distincte d'une règle métier violée : rien n'est fautif dans la demande, c'est le service qui
 * manque. La distinction compte à l'écran — « votre question ne convient pas » et « l'assistant est
 * indisponible » n'appellent pas le même geste, et confondre les deux ferait reformuler indéfiniment
 * une question qui n'avait rien à se reprocher.
 */
public class AssistanceIndisponible extends RuntimeException {

    public AssistanceIndisponible(String message) {
        super(message);
    }

    public AssistanceIndisponible(String message, Throwable cause) {
        super(message, cause);
    }
}
