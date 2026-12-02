package ca.vinaitsolution.telesoin.infrastructure.tempsreel;

import ca.vinaitsolution.telesoin.domain.communication.EmetteurJetonMedia;
import ca.vinaitsolution.telesoin.domain.communication.JetonAccesMedia;
import ca.vinaitsolution.telesoin.domain.communication.SessionAppel;
import java.util.Objects;

/**
 * Jeton d'entrée dans la salle, complété des accès au relais TURN de son participant (ADR-0048).
 *
 * <p>Décorateur plutôt que réglage de l'émetteur LiveKit : le relais est indépendant du serveur
 * média, et un poste qui le reçoit l'emploie quel que soit le serveur derrière. Les accès ne
 * partent qu'avec un jeton, c'est-à-dire après que le domaine a vérifié le droit de participer :
 * personne n'obtient d'identifiant de relais sans avoir obtenu le droit d'entrer.
 */
public class EmetteurJetonAvecRelais implements EmetteurJetonMedia {

    private final EmetteurJetonMedia emetteur;
    private final RelaisTurn relais;

    public EmetteurJetonAvecRelais(EmetteurJetonMedia emetteur, RelaisTurn relais) {
        this.emetteur = Objects.requireNonNull(emetteur, "l'émetteur de jetons est obligatoire");
        this.relais = Objects.requireNonNull(relais, "le relais est obligatoire");
    }

    @Override
    public JetonAccesMedia emettre(SessionAppel session, String participant, boolean peutPublier) {
        JetonAccesMedia jeton = emetteur.emettre(session, participant, peutPublier);
        return jeton.avecRelais(relais.accesPour(participant));
    }

    @Override
    public JetonAccesMedia emettrePourLaSalle(String nomDeSalle, String participant, boolean peutPublier) {
        JetonAccesMedia jeton = emetteur.emettrePourLaSalle(nomDeSalle, participant, peutPublier);
        return jeton.avecRelais(relais.accesPour(participant));
    }
}
