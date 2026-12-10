package ca.vinaitsolution.telesoin.application.analytique;

import ca.vinaitsolution.telesoin.domain.journal.FonctionDEmpreinte;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Freine qui essaie des mots de passe sur le flux analytique (critère 11.3, ADR-0098; devis 18.14).
 *
 * <p>Le flux s'authentifie par la base, qui ne verrouille rien : sans ce frein, le flux deviendrait un banc d'essai
 * de mots de passe. Après {@value #ECHECS_ADMIS} échecs pour un même compte dans la fenêtre, il est refusé sans
 * interroger la base jusqu'à la fin de la fenêtre.
 *
 * <p>Les échecs sont retenus par {@link EchecsDuFlux} : en base, ils valent pour toutes les instances de l'API
 * (Devis 17.5, ADR-0210). Retenus par instance, derrière un répartiteur à N instances, le frein admettait N fois
 * {@value #ECHECS_ADMIS} essais par fenêtre. Le nom du compte est condensé avant d'être confié au magasin : une table
 * technique n'a aucune raison de le lire en clair.
 */
public class TentativesDuFlux {

    static final int ECHECS_ADMIS = 5;
    static final Duration FENETRE = Duration.ofMinutes(15);
    private static final String ESPACE = "flux-analytique:";

    private final EchecsDuFlux echecs;
    private final FonctionDEmpreinte empreintes;
    private final Clock horloge;

    public TentativesDuFlux(EchecsDuFlux echecs, FonctionDEmpreinte empreintes, Clock horloge) {
        this.echecs = echecs;
        this.empreintes = empreintes;
        this.horloge = horloge;
    }

    /** L'attente restante si ce compte est freiné, vide sinon. */
    public Optional<Duration> attente(String compte) {
        Instant maintenant = horloge.instant();
        List<Instant> recents = echecs.depuis(cle(compte), maintenant.minus(FENETRE));
        if (recents.size() < ECHECS_ADMIS) {
            return Optional.empty();
        }
        return Optional.of(Duration.between(maintenant, recents.get(0).plus(FENETRE)));
    }

    public void echec(String compte) {
        Instant maintenant = horloge.instant();
        echecs.noter(cle(compte), maintenant, maintenant.minus(FENETRE));
    }

    public void reussite(String compte) {
        echecs.effacer(cle(compte));
    }

    private String cle(String compte) {
        return empreintes.calculer(ESPACE + compte).valeur();
    }
}
