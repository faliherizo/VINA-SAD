package ca.vinaitsolution.telesoin.application.communication;

import ca.vinaitsolution.telesoin.application.suivi.PorteeDuDossier;
import ca.vinaitsolution.telesoin.domain.communication.DepotReglageDesRappels;
import ca.vinaitsolution.telesoin.domain.communication.Rappel;
import ca.vinaitsolution.telesoin.domain.communication.ReglageDesRappels;
import ca.vinaitsolution.telesoin.domain.consentement.AccesAuDossier;
import ca.vinaitsolution.telesoin.domain.mesure.DepotMesuresAttendues;
import ca.vinaitsolution.telesoin.domain.mesure.MesureAttendue;
import ca.vinaitsolution.telesoin.domain.mesure.StatutMesureAttendue;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;

/**
 * Rappels de prise de mesure d'un usager (sections 10.3 et 10.4 de l'avis).
 *
 * <p>Les rappels sont <strong>calculés</strong> depuis les occurrences attendues, jamais stockés
 * (décision AD-17). Ils ne peuvent donc pas se désynchroniser du protocole : changer une fréquence
 * change les rappels au même instant.
 *
 * <p>Seuls les rappels pertinents sont renvoyés — ni trop tôt, où ils sont oubliés, ni trop tard, où
 * ils deviennent une réprimande.
 *
 * <p><strong>Portée</strong> (FONC-T01). Les rappels d'un usager se lisent sous le titre de
 * consultation de son dossier : un rôle limité à l'équipe ne les lit que pour les usagers de ses
 * équipes, comme le reste du dossier — refusés entiers ailleurs, avec la raison.
 */
public class ConsulterMesRappels {

    private static final int OCCURRENCES_EXAMINEES = 40;

    private final DepotMesuresAttendues depotMesuresAttendues;
    private final PorteeDuDossier portee;
    private final DepotReglageDesRappels depotReglage;
    private final Clock horloge;

    public ConsulterMesRappels(DepotMesuresAttendues depotMesuresAttendues,
                               PorteeDuDossier portee,
                               DepotReglageDesRappels depotReglage, Clock horloge) {
        this.depotMesuresAttendues = depotMesuresAttendues;
        this.portee = portee;
        this.depotReglage = depotReglage;
        this.horloge = horloge;
    }

    public record VueRappel(String occurrence, String parametre, String libelle, Instant echeance,
                            boolean enRetard, String message) {
    }

    public List<VueRappel> executer(ContexteAutorisation contexte, IdentifiantUsager usager) {
        Instant maintenant = horloge.instant();

        portee.exigerLAcces(contexte, usager, AccesAuDossier.Action.CONSULTER);

        // L'absence de réglage vaut « le défaut », jamais « pas de rappels » : un établissement
        // qui n'a rien fixé doit tout de même en recevoir.
        ReglageDesRappels reglage = depotReglage.reglageDe(contexte)
                .orElseGet(() -> ReglageDesRappels.parDefaut(contexte.etablissement()));

        return depotMesuresAttendues.recentesDe(contexte, usager, OCCURRENCES_EXAMINEES).stream()
                .filter(occurrence -> occurrence.statut() == StatutMesureAttendue.PLANIFIEE
                        || occurrence.statut() == StatutMesureAttendue.NON_PRISE)
                .map(occurrence -> Rappel.depuis(occurrence, maintenant))
                .filter(rappel -> rappel.estPertinentA(maintenant, reglage))
                .sorted(Comparator.comparing(Rappel::echeance))
                .map(this::versVue)
                .toList();
    }

    private VueRappel versVue(Rappel rappel) {
        return new VueRappel(rappel.occurrence().toString(), rappel.parametre().name(),
                rappel.parametre().libelle(), rappel.echeance(), rappel.enRetard(), rappel.message());
    }

    /**
     * Occurrences présentables, pour les traitements automatisés d'envoi.
     *
     * <p>Le même filtre que l'écran, et pour la même raison : un envoi automatisé qui ne
     * respecterait pas les heures de silence réveillerait les usagers que l'écran, lui, épargne.
     */
    public static List<Rappel> depuisLesOccurrences(List<MesureAttendue> occurrences,
                                                    Instant maintenant, ReglageDesRappels reglage) {
        return occurrences.stream()
                .map(occurrence -> Rappel.depuis(occurrence, maintenant))
                .filter(rappel -> rappel.estPertinentA(maintenant, reglage))
                .toList();
    }
}
