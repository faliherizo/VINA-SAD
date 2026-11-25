package ca.vinaitsolution.telesoin.application.evaluation;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.evaluation.DepotExtraction;
import ca.vinaitsolution.telesoin.domain.evaluation.JeuDeDonnees;
import ca.vinaitsolution.telesoin.domain.evaluation.PeriodeExtraction;
import ca.vinaitsolution.telesoin.domain.evaluation.SelsDePseudonymisation;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.util.List;
import java.util.function.Consumer;

/**
 * Extraction d'un jeu de données d'évaluation (section 16 de l'avis, question 14).
 *
 * <p>Sans cette capacité, quatorze mois de collecte resteraient inexploitables par l'équipe
 * d'évaluation — dans un projet qui est autant une évaluation qu'un soin. C'est l'écart qui pesait le
 * plus lourd après l'éditeur de protocoles.
 *
 * <p>L'extraction est journalisée : savoir qui a sorti quelles données, et quand, fait partie de la
 * traçabilité des accès attendue à la section 15.
 */
public class ExtraireJeuDeDonnees {

    private final DepotExtraction depotExtraction;
    private final SelsDePseudonymisation sels;

    /** @param sels le sel de chaque établissement, au coffre de clés (ADR-0101) */
    public ExtraireJeuDeDonnees(DepotExtraction depotExtraction, SelsDePseudonymisation sels) {
        this.depotExtraction = depotExtraction;
        this.sels = sels;
    }

    /**
     * Parcourt le jeu demandé et remet chaque ligne au consommateur, au fil de la lecture.
     *
     * <p>La méthode ne renvoie rien : renvoyer une liste annulerait tout le bénéfice du flux.
     */
    @Journalise(ActeJournalise.EXTRAIRE_DONNEES)
    public void executer(ContexteAutorisation contexte, JeuDeDonnees jeu, PeriodeExtraction periode,
                         Consumer<List<String>> consommateur) {
        verifierLAcces(contexte);
        depotExtraction.parcourir(contexte, jeu, periode, sels.courant(contexte.etablissement()), consommateur);
    }

    /**
     * Refuse l'extraction avant tout envoi (DYN-09).
     *
     * <p>Une extraction s'écrit en flux : quand {@link #executer} décide, l'en-tête « 200 » est déjà
     * parti et un refus ne peut plus devenir un 403. L'adresse appelle donc cette vérification
     * d'abord — c'est ce qui permet à la porte du transport de ne plus filtrer par rôle codé.
     */
    public void verifierLAcces(ContexteAutorisation contexte) {
        contexte.exigerPermission("rapports.donnees.extraire",
                Role.ROLE_TS_EXTRACTION, Role.ROLE_TS_PILOTAGE);
    }
}
