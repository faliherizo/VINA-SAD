package ca.vinaitsolution.telesoin.domain.mesure;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** Port de persistance des occurrences de mesure attendues (décision d'architecture AD-04). */
public interface DepotMesuresAttendues {

    void enregistrer(MesureAttendue attendue);

    void enregistrerToutes(List<MesureAttendue> attendues);

    /**
     * Occurrences auxquelles une mesure pourrait se rattacher : même usager, même paramètre, fenêtre
     * englobant l'heure de prise, et statut encore ouvert à la résolution — {@code PLANIFIEE} ou
     * {@code NON_PRISE}, cette dernière autorisant la bascule rétroactive vers
     * {@code PRISE_NON_TRANSMISE}.
     */
    List<MesureAttendue> candidatesPourRapprochement(IdentifiantUsager usager, Parametre parametre,
                                                     Instant prisA);

    /** Occurrences dont la fenêtre est close et qui n'ont encore reçu aucune donnée. */
    List<MesureAttendue> echuesNonResolues(Instant maintenant, int limite);

    List<MesureAttendue> recentes(ContexteAutorisation contexte, IdentifiantUsager usager,
                                  Parametre parametre, int limite);

    /**
     * Occurrences récentes tous paramètres confondus. Sert au calcul de l'adhésion : c'est le
     * rapport des occurrences satisfaites aux occurrences attendues, décomposé par cause, qui
     * distingue un défaut d'adhésion d'un défaut de connectivité (questions 7 et 12 de l'avis).
     */
    List<MesureAttendue> recentesDe(ContexteAutorisation contexte, IdentifiantUsager usager, int limite);

    Optional<MesureAttendue> parIdentifiant(ContexteAutorisation contexte, java.util.UUID identifiant);
}
