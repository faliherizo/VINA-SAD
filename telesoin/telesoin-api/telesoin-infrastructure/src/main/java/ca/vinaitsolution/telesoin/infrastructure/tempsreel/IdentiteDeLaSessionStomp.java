package ca.vinaitsolution.telesoin.infrastructure.tempsreel;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.security.Principal;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.stereotype.Component;

/**
 * Établit l'identité d'une session temps réel, à la connexion.
 *
 * <p>Une subtilité du protocole rend cet intercepteur nécessaire, et elle coûte cher à découvrir :
 * les en-têtes d'identité voyagent sur la trame <strong>CONNECT</strong>, une seule fois, et
 * <em>non</em> sur chaque envoi. Les lire au niveau de la méthode qui traite un message ne rend
 * donc rien, sans la moindre erreur — le message est simplement ignoré, et l'on cherche longtemps
 * du côté du routage.
 *
 * <p>L'identité est donc capturée ici, une fois, et rangée dans les attributs de session. Elle est
 * aussi posée comme <em>principal</em>, ce qui est indispensable au routage des files individuelles :
 * sans principal, un refus adressé à son auteur ne trouve pas de destinataire et se perd.
 *
 * <p>Une connexion sans identité est <strong>refusée à la poignée de main</strong> plutôt que tolérée
 * puis rejetée message par message : un client qui croit être connecté et dont rien ne part est plus
 * difficile à diagnostiquer qu'un client qui ne se connecte pas.
 */
@Component
public class IdentiteDeLaSessionStomp implements ChannelInterceptor {

    static final String ATTRIBUT_UTILISATEUR = "telesoin.utilisateur";
    static final String ATTRIBUT_ETABLISSEMENT = "telesoin.etablissement";
    static final String ATTRIBUT_ROLES = "telesoin.roles";

    private static final String ENTETE_UTILISATEUR = "X-Telesoin-Utilisateur";
    private static final String ENTETE_ETABLISSEMENT = "X-Telesoin-Etablissement";
    private static final String ENTETE_ROLES = "X-Telesoin-Roles";

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel canal) {
        StompHeaderAccessor accesseur =
                MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);

        if (accesseur == null || !StompCommand.CONNECT.equals(accesseur.getCommand())) {
            return message;
        }

        String utilisateur = premier(accesseur, ENTETE_UTILISATEUR);
        String etablissement = premier(accesseur, ENTETE_ETABLISSEMENT);

        if (estVide(utilisateur) || estVide(etablissement)) {
            throw new IllegalArgumentException(
                    "Connexion temps réel sans identité : l'utilisateur et l'établissement sont "
                            + "attendus sur la trame CONNECT.");
        }

        Map<String, Object> attributs = accesseur.getSessionAttributes();
        if (attributs != null) {
            attributs.put(ATTRIBUT_UTILISATEUR, utilisateur);
            attributs.put(ATTRIBUT_ETABLISSEMENT, etablissement);
            attributs.put(ATTRIBUT_ROLES, premier(accesseur, ENTETE_ROLES));
        }

        // Sans principal, une file individuelle n'a pas de destinataire : le refus adressé à son
        // auteur partirait dans le vide.
        accesseur.setUser(new UtilisateurTempsReel(utilisateur));
        return message;
    }

    /** Reconstitue le contexte d'autorisation d'une session déjà connectée. */
    static ContexteAutorisation contexteDe(Map<String, Object> attributs) {
        if (attributs == null) {
            throw new IllegalStateException("Session temps réel sans attributs : identité perdue.");
        }
        String utilisateur = (String) attributs.get(ATTRIBUT_UTILISATEUR);
        String etablissement = (String) attributs.get(ATTRIBUT_ETABLISSEMENT);
        String roles = (String) attributs.get(ATTRIBUT_ROLES);

        return new ContexteAutorisation(utilisateur, new IdentifiantEtablissement(etablissement),
                Set.of(), rolesDepuis(roles));
    }

    /**
     * Interprète la liste de rôles.
     *
     * <p>Un rôle inconnu n'accorde rien : il est ignoré sans erreur bruyante, exactement comme dans
     * le filtre d'identité HTTP. Les deux voies doivent se comporter pareil, sans quoi une même
     * personne aurait des droits différents selon le transport.
     */
    static Set<Role> rolesDepuis(String entete) {
        Set<Role> retenus = EnumSet.noneOf(Role.class);
        if (entete == null || entete.isBlank()) {
            return retenus;
        }
        Arrays.stream(entete.split(",")).map(String::trim).filter(valeur -> !valeur.isEmpty())
                .forEach(valeur -> {
                    try {
                        retenus.add(Role.valueOf(valeur));
                    } catch (IllegalArgumentException roleInconnu) {
                        // Refus par défaut : un rôle inconnu n'accorde rien.
                    }
                });
        return retenus;
    }

    private static String premier(StompHeaderAccessor accesseur, String nom) {
        return accesseur.getFirstNativeHeader(nom);
    }

    private static boolean estVide(String valeur) {
        return valeur == null || valeur.isBlank();
    }

    /** Principal minimal : seul le nom compte, et il sert au routage des files individuelles. */
    record UtilisateurTempsReel(String nom) implements Principal {

        @Override
        public String getName() {
            return nom;
        }
    }
}
