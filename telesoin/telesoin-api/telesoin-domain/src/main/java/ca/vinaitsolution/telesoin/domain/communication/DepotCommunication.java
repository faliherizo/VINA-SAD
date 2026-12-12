package ca.vinaitsolution.telesoin.domain.communication;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.PorteeDeLecture;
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
     * pas des messages à lire. Il ne compte que ceux de <strong>l'autre côté du fil</strong>
     * ({@link Message#seLitDuCoteDe}) : pour l'équipe, ceux de l'usager et de son proche; pour eux, ceux de l'équipe
     * (US-633). Le message d'une collègue ne se lit pas pour l'équipe — son drapeau « lu » dit que l'usager l'a lu. Le calcul est fait en base parce qu'il porte sur toute la
     * correspondance de l'établissement — le ramener en mémoire pour compter reviendrait à charger
     * des milliers de lignes pour afficher une pastille.
     *
     * <p>Le filtrage par titre d'accès n'est pas fait ici : le dépôt rend ce que l'établissement
     * contient, et c'est le cas d'utilisation qui retire ce que le demandeur n'a pas le droit de
     * voir. Mélanger les deux ferait dépendre une règle d'habilitation d'une requête SQL.
     *
     * <p>La portée d'équipe (FONC-T01) fait exception, parce qu'elle borne la liste avant la limite :
     * filtrée après coup, une messagerie de cinquante fils pris dans tout l'établissement n'en
     * montrerait que trois à qui n'en lit que ceux de ses équipes, et en tairait d'autres. Elle porte
     * sur l'équipe responsable de l'épisode ouvert de l'usager du fil.
     */
    List<Conversation> conversations(ContexteAutorisation contexte, String lecteur, PorteeDeLecture portee,
                                     int limite);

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
