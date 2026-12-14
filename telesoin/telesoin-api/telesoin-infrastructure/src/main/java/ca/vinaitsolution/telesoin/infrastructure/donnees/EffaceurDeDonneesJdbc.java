package ca.vinaitsolution.telesoin.infrastructure.donnees;

import ca.vinaitsolution.telesoin.domain.donnees.Effacement;
import ca.vinaitsolution.telesoin.domain.donnees.EffaceurDeDonnees;
import ca.vinaitsolution.telesoin.domain.donnees.InstructionDeDestruction;
import ca.vinaitsolution.telesoin.domain.donnees.JournalDEffacement;
import ca.vinaitsolution.telesoin.domain.donnees.OperationDEffacement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.CloisonnementDeLaBase;
import ca.vinaitsolution.telesoin.infrastructure.donnees.PerimetreDeLaDestruction.Plan;
import ca.vinaitsolution.telesoin.infrastructure.donnees.PerimetreDeLaDestruction.Relation;
import ca.vinaitsolution.telesoin.infrastructure.donnees.PerimetreDeLaDestruction.TableAEffacer;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Efface de la base les lignes visées par une instruction de destruction (FONC-S06, FONC-S07).
 *
 * <p>Seule classe de la plateforme qui supprime des lignes par une instruction SQL écrite à la main,
 * et admise comme telle par {@code AucuneSuppressionPhysiqueArchitectureTest} : la destruction est
 * précisément le cas où le contrat (10.23.06) exige ce que le reste de la plateforme s'interdit.
 *
 * <p>Tout se fait en une transaction : le plan ({@link PerimetreDeLaDestruction}), l'effacement lot
 * par lot ({@link OrdreDeDestruction}) avec le nombre de lignes et l'empreinte SHA-256 de leur
 * contenu, le recomptage par la même sélection, puis l'inscription du journal par l'appelant. Si le
 * recomptage trouve une ligne, ou si quoi que ce soit échoue, rien n'est effacé ni inscrit.
 *
 * <p>La transaction s'annonce à la base par {@code telesoin.destruction_en_cours}, qui désigne
 * l'instruction exécutée; la base vérifie elle-même ce qu'elle ouvre. Une destruction de
 * fin de contrat fait céder les verrous en ajout seul du journal (041), du registre de sécurité (046)
 * et des versions publiées — pour cette instruction, cet établissement clôturé, et nulle autre ligne
 * (Liquibase 051). L'historique clinique (062) cède aussi à la destruction d'un usager, pour ses seules
 * lignes : le journal et le registre, eux, ne s'ouvrent qu'à la fin du contrat. Une destruction de pièces
 * jointes (ADR-0091, Liquibase 131) n'ouvre que les lignes des pièces que l'instruction nomme.
 *
 * <p>Ce qui diffère d'un SGBD à l'autre — l'annonce, le catalogue des clés, l'effacement d'un lot et son
 * empreinte — passe par {@link EffacementParSgbd}, choisi par le dialecte configuré (US-609-g, ADR-0230) :
 * paramètre local et {@code delete … returning} sur PostgreSQL, {@code SESSION_CONTEXT} et suppressions
 * table par table sur SQL Server (304). L'effacement n'existe pas sur la base en mémoire du développement.
 */
@Component
public class EffaceurDeDonneesJdbc implements EffaceurDeDonnees {

    private final NamedParameterJdbcTemplate jdbc;
    private final SchemaDeLaBase schema;
    private final TransactionTemplate transaction;
    private final Clock horloge;
    private final CloisonnementDeLaBase cloisonnement;
    private final DialecteSql dialecte;
    private final CodesDesAutresEtablissements codes;

    /*
     * Sept paramètres, au-delà du seuil de quatre : des collaborateurs injectés par Spring, chacun d'une nature distincte
     * (JDBC, catalogue, transactions, horloge, cloisonnement, SGBD, codes possédés ailleurs); les grouper ne créerait
     * qu'un sac sans comportement.
     */
    @SuppressWarnings("java:S107")
    public EffaceurDeDonneesJdbc(NamedParameterJdbcTemplate jdbc, SchemaDeLaBase schema,
                                 PlatformTransactionManager transactions, Clock horloge,
                                 CloisonnementDeLaBase cloisonnement, DialecteSql dialecte,
                                 CodesDesAutresEtablissements codes) {
        this.jdbc = jdbc;
        this.schema = schema;
        this.transaction = new TransactionTemplate(transactions);
        this.horloge = horloge;
        this.cloisonnement = cloisonnement;
        this.dialecte = dialecte;
        this.codes = codes;
    }

    @Override
    public boolean usagerPresent(IdentifiantEtablissement etablissement, UUID usager) {
        Long presents = jdbc.queryForObject(
                "select count(*) from usager where identifiant = :usager and etablissement = :etablissement",
                new MapSqlParameterSource("usager", dialecte.versBase(usager))
                        .addValue("etablissement", etablissement.code()), Long.class);
        return presents != null && presents > 0;
    }

    /**
     * La transaction d'effacement est restreinte à l'établissement de l'instruction (critère 13.9, ADR-0090) : lancée
     * par l'exploitation, hors cloisonnement, elle ne peut pourtant rien effacer d'un autre établissement. Les codes
     * de protocole des autres établissements sont lus avant, sous le contournement de la vérification d'unicité
     * ({@link CodesDesAutresEtablissements}).
     */
    @Override
    public JournalDEffacement effacer(InstructionDeDestruction instruction,
                                      Function<Effacement, JournalDEffacement> consigner) {
        IdentifiantEtablissement etablissement = instruction.consignation().etablissement();
        MapSqlParameterSource parametres = parametres(instruction).addValue("protocolesDAutresEtablissements",
                codes.protocoles(etablissement));
        return cloisonnement.restreindreA(etablissement,
                () -> transaction.execute(etat -> effacerSousRestriction(instruction, parametres, consigner)));
    }

    private JournalDEffacement effacerSousRestriction(InstructionDeDestruction instruction,
                                                      MapSqlParameterSource parametres,
                                                      Function<Effacement, JournalDEffacement> consigner) {
        Instant debut = horloge.instant();
        jdbc.queryForObject(effacement().annonce(), parametres, String.class);
        List<Relation> relations = relations();
        Plan plan = new PerimetreDeLaDestruction().planifier(instruction.termes().cible().portee(),
                schema.tables(), relations);
        List<OperationDEffacement> operations = new ArrayList<>();
        for (List<TableAEffacer> lot : OrdreDeDestruction.lots(plan.effacees(), relations)) {
            operations.addAll(effacement().effacer(jdbc, lot, relations, parametres));
        }
        List<OperationDEffacement> verifiees = operations.stream()
                .sorted(Comparator.comparing(OperationDEffacement::table))
                .map(operation -> recompter(operation, plan, parametres)).toList();
        JournalDEffacement journal = consigner.apply(new Effacement(verifiees, plan.conservees(), debut,
                horloge.instant()));
        jdbc.queryForObject(effacement().retraitDeLAnnonce(), parametres, String.class);
        return journal;
    }

    private MapSqlParameterSource parametres(InstructionDeDestruction instruction) {
        UUID usager = instruction.termes().cible().usager().orElse(null);
        UUID identifiant = instruction.consignation().identifiant();
        return new MapSqlParameterSource("etablissement", instruction.consignation().etablissement().code())
                .addValue("usager", dialecte.versBase(usager), dialecte.typeUuid())
                .addValue("usagerTexte", usager == null ? null : usager.toString())
                .addValue("instruction", identifiant.toString())
                .addValue("instructionId", dialecte.versBase(identifiant), dialecte.typeUuid());
    }

    private List<Relation> relations() {
        return jdbc.getJdbcTemplate().query(effacement().relations(), (ligne, rang) -> new Relation(
                ligne.getString("table_fille"), ligne.getString("colonne"), ligne.getString("table_parente"),
                ligne.getString("colonne_parente")));
    }

    private OperationDEffacement recompter(OperationDEffacement operation, Plan plan, MapSqlParameterSource parametres) {
        String filtre = plan.effacees().stream().filter(table -> table.nom().equals(operation.table()))
                .findFirst().orElseThrow().filtre();
        Long restantes = jdbc.queryForObject("select count(*) from " + EffacementParSgbd.cite(operation.table())
                + " where " + filtre, parametres, Long.class);
        return new OperationDEffacement(operation.table(), operation.lignes(), operation.empreinte(), restantes);
    }

    /**
     * L'effacement du SGBD servi, résolu à l'usage et non à la construction : un SGBD qui n'en a pas encore (Oracle,
     * sous-lot i-5, ADR-0260) refuse la destruction en se nommant, sans empêcher l'application de démarrer.
     */
    private EffacementParSgbd effacement() {
        return EffacementParSgbd.pour(dialecte.sgbd());
    }
}
