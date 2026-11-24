package ca.vinaitsolution.telesoin.application.clientexterne;

import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.journal.DepotJournal;
import ca.vinaitsolution.telesoin.domain.journal.EntreeJournal;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

/**
 * Consigne au journal d'utilisation chaque appel de l'API d'échange externe par un client admis (critère 19.2 du
 * Devis, ADR-0096) : le client, la méthode, l'adresse et le statut de la réponse, sous le compte de service.
 *
 * <p>Un appel refusé faute d'authentification (jeton absent, invalide, client inconnu ou révoqué) n'a ni auteur ni
 * établissement : il reste au journal technique. Un appel admis mais refusé ensuite — scope manquant, partenaire
 * hors de portée — est consigné, non réussi. La précision ne nomme jamais un usager : l'adresse porte au plus
 * l'identifiant d'une orientation ou d'un mandat.
 */
public class ConsignerLesAppelsExternes {

    private final DepotJournal journal;
    private final Clock horloge;

    public ConsignerLesAppelsExternes(DepotJournal journal, Clock horloge) {
        this.journal = journal;
        this.horloge = horloge;
    }

    /** Un appel servi : par quel client, sur quelle adresse, avec quel statut, commencé quand. */
    public record AppelExterne(String client, String methode, String adresse, int statut, Instant debut) {
    }

    public void consigner(ContexteAutorisation contexte, AppelExterne appel) {
        Instant fin = horloge.instant();
        String precision = "client %s : %s %s → %d".formatted(appel.client(), appel.methode(), appel.adresse(),
                appel.statut());
        journal.consigner(EntreeJournal.de(contexte.etablissement(), contexte.identifiantUtilisateur(),
                        contexte.roles(), ActeJournalise.APPELER_L_API_EXTERNE, null, appel.debut(),
                        Duration.between(appel.debut(), fin).toMillis(), appel.statut() < 400)
                .precisee(tronquee(precision)));
    }

    private static String tronquee(String precision) {
        return precision.length() <= EntreeJournal.PRECISION_MAXIMALE ? precision
                : precision.substring(0, EntreeJournal.PRECISION_MAXIMALE - 1) + "…";
    }
}
