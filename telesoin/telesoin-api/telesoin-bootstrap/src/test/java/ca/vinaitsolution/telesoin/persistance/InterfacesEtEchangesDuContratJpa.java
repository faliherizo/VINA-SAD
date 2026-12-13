package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.usager.DepotEvaluationsRsipa;
import ca.vinaitsolution.telesoin.domain.usager.EvaluationRsipa;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.MotifDeContournement;
import java.nio.charset.StandardCharsets;
import java.sql.Types;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;
import org.springframework.jdbc.core.SqlParameterValue;

/**
 * Ce dont les contrats du lot h-9 (interfaces RSIPA, I-CLSC, DCI, et échanges; US-609-h9, ADR-0229) ont besoin autour
 * des dépôts essayés : des messages du journal des interfaces, des sessions d'appel, des notes et des identifiants
 * sources réels, écrits comme une migration; des traitements lancés sous le contournement des tâches planifiées, comme
 * les relais qui les mènent en service; et des appels lancés ensemble, dont chaque issue — valeur ou refus — est gardée.
 */
public interface InterfacesEtEchangesDuContratJpa extends PlanificationEtTerrainDuContratJpa {

    /** Un instant de référence, à la microseconde : la précision des deux SGBD. */
    Instant LE = Instant.parse("2026-11-24T17:00:00.123456Z");

    /** Le contexte d'un intervenant de cet établissement. */
    static ContexteAutorisation contexte(IdentifiantEtablissement etablissement) {
        return new ContexteAutorisation("contrat.h9", etablissement, Set.of(), Set.of(Role.ROLE_TS_ADMINISTRATION));
    }

    /** Un NAM valide — chiffre de contrôle compris — que nul autre usager du contrat ne porte. */
    static String namValide() {
        while (true) {
            String debut = "CONT" + "%07d".formatted(ThreadLocalRandom.current().nextInt(10_000_000));
            for (int chiffre = 0; chiffre <= 9; chiffre++) {
                if (NumeroAssuranceMaladie.estValide(debut + chiffre)) {
                    return debut + chiffre;
                }
            }
        }
    }

    /** Cet instant, tel que la base le range : sans fuseau, en UTC; un instant absent est lié comme tel. */
    static SqlParameterValue enBase(Instant instant) {
        return new SqlParameterValue(Types.TIMESTAMP,
                instant == null ? null : LocalDateTime.ofInstant(instant, ZoneOffset.UTC));
    }

    /**
     * Cet appel lancé {@link PlanificationEtTerrainDuContratJpa#FILS} fois ensemble : l'issue de chaque fil, sa valeur
     * ou l'exception qu'il a levée.
     */
    static List<Object> issuesEnsemble(Callable<?> appel) throws Exception {
        return new ArrayList<>(PlanificationEtTerrainDuContratJpa.ensemble(() -> {
            try {
                return (Object) appel.call();
            } catch (RuntimeException refus) {
                return refus;
            }
        }));
    }

    /** Ce traitement, sous le contournement des tâches planifiées qui parcourent les établissements. */
    default <T> T ordonnanceur(Supplier<T> traitement) {
        return cloisonnement().contourner(MotifDeContournement.ORDONNANCEUR, traitement);
    }

    /** Un message entrant du journal des interfaces, de ce type ({@code ADT^A03}…), écrit comme une migration. */
    default UUID messageDInterface(IdentifiantEtablissement ici, String type) {
        UUID message = UUID.randomUUID();
        jdbcDeLApplication().update("insert into message_d_interface (identifiant, etablissement, flux, direction, "
                        + "source, type_de_message, identifiant_de_message, version, recu_le, empreinte, contenu) "
                        + "values (?, ?, 'ADT', 'ENTRANT', 'contrat', ?, ?, '2.5.1', ?, ?, ?)",
                dialecte().versBase(message), ici.code(), type, message.toString(), enBase(LE), "0".repeat(64),
                "MSH|contrat".getBytes(StandardCharsets.UTF_8));
        return message;
    }

    /** Une session d'appel avec cet usager, ouverte à cet instant, démarrée et terminée s'ils sont donnés. */
    default UUID sessionDAppel(IdentifiantEtablissement ici, IdentifiantUsager usager, Instant ouvert,
                               Instant demarre, Instant termine) {
        UUID appel = UUID.randomUUID();
        jdbcDeLApplication().update("insert into session_appel (identifiant, usager_id, etablissement, nature_valeur_id, "
                        + "avec_video, ouvert_par, ouvert_a, etat, demarre_a, termine_a) values (?, ?, ?, ?, ?, "
                        + "'inf.h9', ?, ?, ?, ?)", dialecte().versBase(appel), dialecte().versBase(usager.valeur()),
                ici.code(), dialecte().versBase(valeur(ici, "nature-d-appel").valeur()), demarre != null,
                enBase(ouvert), termine == null ? "MANQUE" : "TERMINE", enBase(demarre), enBase(termine));
        return appel;
    }

    /**
     * La fiche de cet usager, qui porte ces identifiants, par code de système source; le système est une valeur du
     * référentiel {@code systeme-source} qui porte ce code en code externe, reprise si l'établissement l'a déjà.
     */
    default void identifiantsSources(IdentifiantEtablissement ici, IdentifiantUsager usager,
                                     Map<String, String> parSysteme) {
        if (parSysteme.isEmpty()) {
            return;
        }
        jdbcDeLApplication().update("insert into fiche_usager (usager_id, etablissement, version) values (?, ?, 1)",
                dialecte().versBase(usager.valeur()), ici.code());
        int rang = 1;
        for (Map.Entry<String, String> identifiant : new TreeMap<>(parSysteme).entrySet()) {
            jdbcDeLApplication().update("insert into fiche_usager_identifiant_source (usager_id, etablissement, rang, "
                            + "systeme_valeur_id, valeur) values (?, ?, ?, ?, ?)", dialecte().versBase(usager.valeur()),
                    ici.code(), rang++, dialecte().versBase(systemeSource(ici, identifiant.getKey()).valeur()),
                    identifiant.getValue());
        }
    }

    private IdentifiantValeur systemeSource(IdentifiantEtablissement ici, String code) {
        List<String> connus = jdbcDeLApplication().queryForList("select id from valeur_referentiel where etablissement "
                + "= ? and type_cle = 'systeme-source' and code_externe = ?", String.class, ici.code(), code);
        return connus.isEmpty() ? valeurCodee(ici, "systeme-source", code)
                : new IdentifiantValeur(UUID.fromString(connus.getFirst()));
    }

    /**
     * Ce dépôt des évaluations, dont chaque versement s'exécute restreint à l'établissement des évaluations versées;
     * un versement vide, qui ne vise personne, passe par le contournement des tâches planifiées.
     */
    default DepotEvaluationsRsipa evaluationsSousLaPortee(DepotEvaluationsRsipa depot) {
        DepotEvaluationsRsipa lectures = sousLaPortee(DepotEvaluationsRsipa.class, depot);
        return new DepotEvaluationsRsipa() {
            @Override
            public Set<String> verser(List<EvaluationRsipa> evaluations) {
                return evaluations.isEmpty() ? ordonnanceur(() -> depot.verser(evaluations))
                        : sous(evaluations.getFirst().etablissement(), () -> depot.verser(evaluations));
            }

            @Override
            public List<EvaluationRsipa> deLUsager(ContexteAutorisation contexte, IdentifiantUsager usager) {
                return lectures.deLUsager(contexte, usager);
            }

            @Override
            public Set<String> dejaVersees(ContexteAutorisation contexte, Collection<String> empreintes) {
                return lectures.dejaVersees(contexte, empreintes);
            }
        };
    }

    /** Une valeur de référentiel de ce type, avec ce code externe s'il est donné. */
    default IdentifiantValeur valeurCodee(IdentifiantEtablissement ici, String type, String codeExterne) {
        IdentifiantValeur valeur = valeur(ici, type);
        jdbcDeLApplication().update("update valeur_referentiel set code_externe = ? where id = ?", codeExterne,
                dialecte().versBase(valeur.valeur()));
        return valeur;
    }

    /** Le code d'une valeur de référentiel. */
    default String code(IdentifiantValeur valeur) {
        return jdbcDeLApplication().queryForObject("select code from valeur_referentiel where id = ?", String.class,
                dialecte().versBase(valeur.valeur()));
    }

    /** Une note d'intervention de cet usager, de ce type, consignée à cet instant. */
    default UUID note(IdentifiantEtablissement ici, IdentifiantUsager usager, IdentifiantValeur type, Instant consignee,
                      UUID rectifiee) {
        UUID note = UUID.randomUUID();
        jdbcDeLApplication().update("insert into note_intervention (identifiant, usager_id, etablissement, "
                        + "type_valeur_id, resume, duree_minutes, note_rectifiee, auteur, realisee_a, consignee_a) "
                        + "values (?, ?, ?, ?, 'Plaie propre', 45, ?, 'inf.h9', ?, ?)", dialecte().versBase(note),
                dialecte().versBase(usager.valeur()), ici.code(), dialecte().versBase(type.valeur()),
                new SqlParameterValue(dialecte().typeUuid(),
                        rectifiee == null ? null : dialecte().versBase(rectifiee)), enBase(LE), enBase(consignee));
        return note;
    }

    /** Un usager de cet établissement, nommé, né le 1er février 1940, avec ce NAM. */
    default IdentifiantUsager usager(IdentifiantEtablissement ici, String nom, String nam) {
        return usagerNomme(ici, "Louise", nom, LocalDate.of(1940, 2, 1), nam);
    }
}
