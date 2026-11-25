package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.alerte.Alerte;
import ca.vinaitsolution.telesoin.domain.evaluation.DepotExtraction;
import ca.vinaitsolution.telesoin.domain.evaluation.JeuDeDonnees;
import ca.vinaitsolution.telesoin.domain.evaluation.PeriodeExtraction;
import ca.vinaitsolution.telesoin.domain.evaluation.Pseudonyme;
import ca.vinaitsolution.telesoin.domain.evaluation.SelDePseudonymisation;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Extraction en flux des jeux de données d'évaluation.
 *
 * <p>La transaction reste ouverte pendant tout le parcours : c'est pourquoi le port reçoit un
 * consommateur plutôt que de renvoyer un flux. Renvoyer un {@code Stream} obligerait l'appelant à le
 * fermer et à rester dans la transaction — une contrainte facile à oublier, et dont l'oubli épuise le
 * bassin de connexions en production.
 *
 * <p>Chaque lot est vidé du contexte de persistance à intervalle régulier : sans cela, Hibernate
 * conserverait en mémoire toutes les entités parcourues et le flux perdrait tout son intérêt.
 */
@Repository
public class DepotExtractionJpa implements DepotExtraction {

    private static final int LOT_DE_VIDAGE = 500;

    @PersistenceContext
    private EntityManager gestionnaire;

    @Override
    @Transactional(readOnly = true)
    public void parcourir(ContexteAutorisation contexte, JeuDeDonnees jeu, PeriodeExtraction periode,
                          SelDePseudonymisation sel, Consumer<List<String>> consommateur) {
        Consumer<List<String>> pseudonymise = ligne -> consommateur.accept(pseudonymiser(ligne, sel));
        switch (jeu) {
            case MESURES -> parcourirMesures(contexte, periode, pseudonymise);
            case MESURES_ATTENDUES -> parcourirOccurrences(contexte, periode, pseudonymise);
            case ALERTES -> parcourirAlertes(contexte, periode, pseudonymise);
            case SUIVIS -> parcourirSuivis(contexte, periode, pseudonymise);
        }
    }

    private void parcourirMesures(ContexteAutorisation contexte, PeriodeExtraction periode,
                                  Consumer<List<String>> consommateur) {
        parcourir("""
                select m from MesureJpa m
                where m.etablissement = :etablissement and m.priseA between :debut and :fin
                order by m.priseA asc
                """, MesureJpa.class, contexte, periode, mesure -> List.of(
                mesure.getUsagerId().toString(),
                mesure.getEtablissement(),
                mesure.getParametre().name(),
                texte(mesure.getValeur()),
                mesure.getUnite().symbole(),
                texte(mesure.getPriseA()),
                texte(mesure.getRecueA()),
                String.valueOf(Duration.between(mesure.getPriseA(), mesure.getRecueA()).getSeconds()),
                mesure.getModeCollecte().name(),
                texte(mesure.getNumeroSerieAppareil())), consommateur);
    }

    private void parcourirOccurrences(ContexteAutorisation contexte, PeriodeExtraction periode,
                                      Consumer<List<String>> consommateur) {
        parcourir("""
                select a from MesureAttendueJpa a
                where a.etablissement = :etablissement and a.echeance between :debut and :fin
                order by a.echeance asc
                """, MesureAttendueJpa.class, contexte, periode, occurrence -> List.of(
                occurrence.getUsagerId().toString(),
                occurrence.getEtablissement(),
                occurrence.getParametre().name(),
                texte(occurrence.getEcheance()),
                String.valueOf(occurrence.getToleranceSecondes()),
                occurrence.getStatut().name(),
                texte(occurrence.getResolueA()),
                texte(occurrence.getBasculeRetroactiveA())), consommateur);
    }

    /**
     * Le motif de fermeture sort sous son code, qui identifie la valeur pour l'échange (ADR-0004), et
     * le faux positif sous la décision prise à la fermeture : l'analyste n'a pas à connaître les
     * attributs de l'établissement pour compter les faux positifs. Un motif désactivé depuis garde
     * son code.
     */
    private void parcourirAlertes(ContexteAutorisation contexte, PeriodeExtraction periode,
                                  Consumer<List<String>> consommateur) {
        Map<UUID, String> codesDesMotifs = codesDesMotifsDeFermeture(contexte);
        parcourir("""
                select a from AlerteJpa a
                where a.etablissement = :etablissement and a.genereeA between :debut and :fin
                order by a.genereeA asc
                """, AlerteJpa.class, contexte, periode, alerte -> List.of(
                alerte.getUsagerId().toString(),
                alerte.getEtablissement(),
                alerte.getCodeRegle(),
                alerte.getNiveau().name(),
                alerte.getParametre().name(),
                texte(alerte.getValeurDeclenchante()),
                texte(alerte.getSeuilBorneInferieure()),
                texte(alerte.getSeuilBorneSuperieure()),
                String.valueOf(alerte.getVersionSeuils()),
                texte(alerte.getGenereeA()),
                texte(alerte.getConsulteeA()),
                texte(alerte.getPriseEnChargeA()),
                texte(alerte.getFermeeA()),
                alerte.getEtat().name(),
                codesDesMotifs.getOrDefault(alerte.getDispositionValeurId(), ""),
                String.valueOf(alerte.isFauxPositif())), consommateur);
    }

    private Map<UUID, String> codesDesMotifsDeFermeture(ContexteAutorisation contexte) {
        return gestionnaire.createQuery("""
                select v from ValeurReferentielJpa v
                where v.etablissement = :etablissement and v.typeCle = :type
                """, ValeurReferentielJpa.class)
                .setParameter("etablissement", contexte.etablissement().code())
                .setParameter("type", Alerte.REFERENTIEL_DU_MOTIF_DE_FERMETURE)
                .getResultStream()
                .collect(Collectors.toMap(ValeurReferentielJpa::id, ValeurReferentielJpa::code));
    }

    private void parcourirSuivis(ContexteAutorisation contexte, PeriodeExtraction periode,
                                 Consumer<List<String>> consommateur) {
        parcourir("""
                select e from EpisodeSuiviJpa e
                where e.etablissement = :etablissement and e.activeA between :debut and :fin
                order by e.activeA asc
                """, EpisodeSuiviJpa.class, contexte, periode, episode -> List.of(
                episode.getUsagerId().toString(),
                episode.getEtablissement(),
                episode.getCodeProtocole(),
                String.valueOf(episode.getVersionProtocole()),
                episode.getEtat().name(),
                texte(episode.getActiveA()),
                texte(episode.getClotureA())), consommateur);
    }

    private <T> void parcourir(String requete, Class<T> type, ContexteAutorisation contexte,
                               PeriodeExtraction periode, java.util.function.Function<T, List<String>> conversion,
                               Consumer<List<String>> consommateur) {
        try (Stream<T> flux = gestionnaire.createQuery(requete, type)
                .setParameter("etablissement", contexte.etablissement().code())
                .setParameter("debut", periode.debut())
                .setParameter("fin", periode.fin())
                .getResultStream()) {

            int lues = 0;
            for (var iterateur = flux.iterator(); iterateur.hasNext(); ) {
                consommateur.accept(conversion.apply(iterateur.next()));
                if (++lues % LOT_DE_VIDAGE == 0) {
                    // Sans ce vidage, Hibernate garderait toutes les entités parcourues en mémoire
                    // et l'extraction en flux n'aurait plus rien d'un flux.
                    gestionnaire.clear();
                }
            }
        }
    }

    /**
     * La première valeur de chaque ligne est l'identifiant de l'usager : elle devient son pseudonyme, suivi de la
     * version du sel. L'identifiant ne quitte jamais l'adaptateur.
     */
    private static List<String> pseudonymiser(List<String> ligne, SelDePseudonymisation sel) {
        List<String> sortie = new ArrayList<>(ligne.size() + 1);
        sortie.add(Pseudonyme.sous(new IdentifiantUsager(UUID.fromString(ligne.getFirst())), sel).valeur());
        sortie.add(String.valueOf(sel.version()));
        sortie.addAll(ligne.subList(1, ligne.size()));
        return sortie;
    }

    private String texte(Object valeur) {
        return valeur == null ? "" : valeur.toString();
    }

    private String texte(Instant instant) {
        return instant == null ? "" : instant.toString();
    }

    /** Utilitaire de tests et de diagnostic : les colonnes attendues d'un jeu. */
    public static List<String> entetes(JeuDeDonnees jeu) {
        return new ArrayList<>(jeu.entetes());
    }
}
