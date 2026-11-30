package ca.vinaitsolution.telesoin.domain.rappel;

import ca.vinaitsolution.telesoin.domain.communication.CanalCommunication;
import ca.vinaitsolution.telesoin.domain.communication.EnvoiNotification;
import ca.vinaitsolution.telesoin.domain.mesure.MesureAttendue;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Rappel de prise de mesure, <strong>dérivé d'une occurrence attendue</strong> (décision AD-17).
 *
 * <p>Aucun calendrier de rappels n'est planifié séparément. Deux calendriers parallèles divergent
 * toujours : si le protocole change, les occurrences suivent, tandis que des rappels planifiés à part
 * continueraient de réclamer des mesures qui ne sont plus attendues. Pour un usager âgé, c'est le
 * meilleur moyen de perdre sa confiance — et donc son adhésion.
 *
 * <p>Le message est délibérément neutre : il nomme la mesure à prendre, jamais une valeur, un seuil
 * ni un motif d'alerte.
 */
public record Rappel(UUID occurrence, IdentifiantUsager usager, IdentifiantEtablissement etablissement,
                     Parametre parametre, Instant echeance, boolean enRetard) {

    public static Rappel depuis(MesureAttendue occurrence, Instant maintenant) {
        return new Rappel(occurrence.identifiant(), occurrence.usager(), occurrence.etablissement(),
                occurrence.parametre(), occurrence.echeance(),
                maintenant.isAfter(occurrence.fenetre().fin()));
    }

    /** Message destiné à l'usager. Aucun contenu clinique, quel que soit le canal. */
    public String message() {
        return enRetard
                ? "Votre mesure de %s n'a pas encore été reçue.".formatted(libelleSimple())
                : "C'est bientôt l'heure de votre mesure de %s.".formatted(libelleSimple());
    }

    /**
     * Ce rappel est-il présentable maintenant, selon le réglage de son établissement ?
     *
     * <p>Le réglage décide seul : avance, grâce et heures de silence. La fenêtre de douze heures
     * qui vivait ici était une constante enfouie — elle laissait passer les rappels de trois
     * heures du matin, et personne ne pouvait la corriger sans recompiler.
     */
    public boolean estPertinentA(Instant maintenant, ReglageDesRappels reglage) {
        return reglage != null && reglage.autorise(echeance, maintenant);
    }

    public Optional<Duration> retard(Instant maintenant) {
        return enRetard ? Optional.of(Duration.between(echeance, maintenant)) : Optional.empty();
    }

    private String libelleSimple() {
        return parametre.libelle().toLowerCase();
    }

    /**
     * L'envoi de ce rappel par un canal sans contenu clinique : le message neutre seulement, jamais la mesure
     * attendue ni sa valeur.
     */
    public EnvoiNotification envoiNeutre(CanalCommunication canal, String destinataire, Instant maintenant) {
        return new EnvoiNotification(UUID.randomUUID(), usager, etablissement, canal, destinataire, message(), false,
                maintenant, true, occurrence);
    }
}
