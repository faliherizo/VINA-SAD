package ca.vinaitsolution.telesoin.domain.communication;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Port de la messagerie et des notifications. */
public interface DepotCommunication {

    void enregistrerMessage(Message message);

    Page<Message> fil(ContexteAutorisation contexte, IdentifiantUsager usager, Pagination pagination);

    List<Message> messagesNonLus(ContexteAutorisation contexte, IdentifiantUsager usager);

    java.util.Optional<Message> message(ContexteAutorisation contexte, UUID identifiant);

    /**
     * Fils de l'établissement où au moins un message existe, du plus récemment actif au plus ancien.
     *
     * <p>Le compte de non-lus exclut les messages de {@code lecteur} : ses propres envois ne sont
     * pas des messages à lire. Le calcul est fait en base parce qu'il porte sur toute la
     * correspondance de l'établissement — le ramener en mémoire pour compter reviendrait à charger
     * des milliers de lignes pour afficher une pastille.
     *
     * <p>Le filtrage par titre d'accès n'est pas fait ici : le dépôt rend ce que l'établissement
     * contient, et c'est le cas d'utilisation qui retire ce que le demandeur n'a pas le droit de
     * voir. Mélanger les deux ferait dépendre une règle d'habilitation d'une requête SQL.
     */
    List<Conversation> conversations(ContexteAutorisation contexte, String lecteur, int limite);

    void consignerEnvoi(EnvoiNotification envoi);

    /**
     * Occurrences de mesure déjà rappelées à cet usager <strong>avec succès</strong> depuis
     * {@code depuis} — évite de rappeler deux fois la même mesure.
     *
     * <p>Un envoi dont le transport a échoué n'en fait pas partie : le rappel reste dû, et le
     * passage suivant le retente.
     */
    List<UUID> occurrencesDejaRappelees(IdentifiantUsager usager, Instant depuis);
}
