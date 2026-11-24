package ca.vinaitsolution.telesoin.infrastructure.donnees;

import ca.vinaitsolution.telesoin.domain.donnees.Effacement;
import ca.vinaitsolution.telesoin.domain.donnees.EffaceurDeDonnees;
import ca.vinaitsolution.telesoin.domain.donnees.InstructionDeDestruction;
import ca.vinaitsolution.telesoin.domain.donnees.JournalDEffacement;
import ca.vinaitsolution.telesoin.domain.donnees.OperationDEffacement;
import ca.vinaitsolution.telesoin.domain.journal.Empreinte;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.infrastructure.donnees.PerimetreDeLaDestruction.Plan;
import ca.vinaitsolution.telesoin.infrastructure.donnees.PerimetreDeLaDestruction.Relation;
import ca.vinaitsolution.telesoin.infrastructure.donnees.PerimetreDeLaDestruction.TableAEffacer;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.CloisonnementDeLaBase;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Efface de PostgreSQL les lignes visées par une instruction de destruction (FONC-S06, FONC-S07).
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
 * <p>La transaction s'annonce à la base par le paramètre local {@code telesoin.destruction_en_cours},
 * qui désigne l'instruction exécutée; la base vérifie elle-même ce qu'elle ouvre. Une destruction de
 * fin de contrat fait céder les verrous en ajout seul du journal (041), du registre de sécurité (046)
 * et des versions publiées — pour cette instruction, cet établissement clôturé, et nulle autre ligne
 * (Liquibase 051). L'historique clinique (062) cède aussi à la destruction d'un usager, pour ses seules
 * lignes : le journal et le registre, eux, ne s'ouvrent qu'à la fin du contrat. Une destruction de pièces
 * jointes (ADR-0091, Liquibase 131) n'ouvre que les lignes des pièces que l'instruction nomme. L'effacement repose
 * sur des fonctions de PostgreSQL ({@code sha256}, {@code set_config}) : il n'existe pas sur la base
 * en mémoire du développement.
 */
@Component
public class EffaceurDeDonneesJdbc implements EffaceurDeDonnees {

    private static final String RELATIONS = """
            select fille.relname as table_fille, colonne.attname as colonne,
                   parente.relname as table_parente, cle.attname as colonne_parente
            from pg_constraint contrainte
            join pg_class fille on fille.oid = contrainte.conrelid
            join pg_class parente on parente.oid = contrainte.confrelid
            join pg_namespace espace on espace.oid = fille.relnamespace
            join pg_attribute colonne on colonne.attrelid = contrainte.conrelid and colonne.attnum = contrainte.conkey[1]
            join pg_attribute cle on cle.attrelid = contrainte.confrelid and cle.attnum = contrainte.confkey[1]
            where contrainte.contype = 'f' and cardinality(contrainte.conkey) = 1 and espace.nspname = current_schema()
            """;

    private final NamedParameterJdbcTemplate jdbc;
    private final SchemaDeLaBase schema;
    private final TransactionTemplate transaction;
    private final Clock horloge;
    private final CloisonnementDeLaBase cloisonnement;

    public EffaceurDeDonneesJdbc(NamedParameterJdbcTemplate jdbc, SchemaDeLaBase schema,
                                 PlatformTransactionManager transactions, Clock horloge,
                                 CloisonnementDeLaBase cloisonnement) {
        this.jdbc = jdbc;
        this.schema = schema;
        this.transaction = new TransactionTemplate(transactions);
        this.horloge = horloge;
        this.cloisonnement = cloisonnement;
    }

    @Override
    public boolean usagerPresent(IdentifiantEtablissement etablissement, UUID usager) {
        return Boolean.TRUE.equals(jdbc.queryForObject(
                "select exists (select 1 from usager where identifiant = :usager and etablissement = :etablissement)",
                new MapSqlParameterSource("usager", usager).addValue("etablissement", etablissement.code()),
                Boolean.class));
    }

    /**
     * La transaction d'effacement est restreinte à l'établissement de l'instruction (critère 13.9, ADR-0090) : lancée
     * par l'exploitation, hors cloisonnement, elle ne peut pourtant rien effacer d'un autre établissement.
     */
    @Override
    public JournalDEffacement effacer(InstructionDeDestruction instruction,
                                      Function<Effacement, JournalDEffacement> consigner) {
        return cloisonnement.restreindreA(instruction.consignation().etablissement(),
                () -> effacerSousRestriction(instruction, consigner));
    }

    private JournalDEffacement effacerSousRestriction(InstructionDeDestruction instruction,
                                                      Function<Effacement, JournalDEffacement> consigner) {
        return transaction.execute(etat -> {
            Instant debut = horloge.instant();
            MapSqlParameterSource parametres = parametres(instruction);
            jdbc.queryForObject("select set_config('telesoin.destruction_en_cours', :instruction, true)",
                    parametres, String.class);
            List<Relation> relations = relations();
            Plan plan = new PerimetreDeLaDestruction().planifier(instruction.termes().cible().portee(),
                    schema.tables(), relations);
            List<OperationDEffacement> operations = new ArrayList<>();
            for (List<TableAEffacer> lot : OrdreDeDestruction.lots(plan.effacees(), relations)) {
                operations.addAll(effacer(lot, parametres));
            }
            List<OperationDEffacement> verifiees = operations.stream()
                    .sorted(Comparator.comparing(OperationDEffacement::table))
                    .map(operation -> recompter(operation, plan, parametres)).toList();
            return consigner.apply(new Effacement(verifiees, plan.conservees(), debut, horloge.instant()));
        });
    }

    private static MapSqlParameterSource parametres(InstructionDeDestruction instruction) {
        UUID usager = instruction.termes().cible().usager().orElse(null);
        return new MapSqlParameterSource("etablissement", instruction.consignation().etablissement().code())
                .addValue("usager", usager)
                .addValue("usagerTexte", usager == null ? null : usager.toString())
                .addValue("instruction", instruction.consignation().identifiant().toString());
    }

    private List<Relation> relations() {
        return jdbc.getJdbcTemplate().query(RELATIONS, (ligne, rang) -> new Relation(ligne.getString("table_fille"),
                ligne.getString("colonne"), ligne.getString("table_parente"), ligne.getString("colonne_parente")));
    }

    /**
     * Un lot en une instruction : chaque table dans sa propre expression {@code delete … returning},
     * dont on garde le nombre de lignes et l'empreinte du contenu, triée pour être reproductible.
     */
    private List<OperationDEffacement> effacer(List<TableAEffacer> lot, MapSqlParameterSource parametres) {
        String suppressions = IntStream.range(0, lot.size()).mapToObj(rang -> "e%d as (delete from %s where %s returning %s.*)"
                .formatted(rang, cite(lot.get(rang).nom()), lot.get(rang).filtre(), cite(lot.get(rang).nom())))
                .collect(Collectors.joining(", "));
        String bilans = IntStream.range(0, lot.size()).mapToObj(rang -> ("select %d as rang, count(*) as lignes, "
                        + "encode(sha256(convert_to(coalesce(string_agg(ligne::text, E'\\n' order by ligne::text), ''), "
                        + "'UTF8')), 'hex') as empreinte from e%d ligne").formatted(rang, rang))
                .collect(Collectors.joining(" union all "));
        return jdbc.query("with " + suppressions + " " + bilans + " order by rang", parametres, (ligne, numero) ->
                new OperationDEffacement(lot.get(ligne.getInt("rang")).nom(), ligne.getLong("lignes"),
                        new Empreinte(ligne.getString("empreinte")), 0));
    }

    private OperationDEffacement recompter(OperationDEffacement operation, Plan plan, MapSqlParameterSource parametres) {
        String filtre = plan.effacees().stream().filter(table -> table.nom().equals(operation.table()))
                .findFirst().orElseThrow().filtre();
        Long restantes = jdbc.queryForObject("select count(*) from " + cite(operation.table()) + " where " + filtre,
                parametres, Long.class);
        return new OperationDEffacement(operation.table(), operation.lignes(), operation.empreinte(), restantes);
    }

    /* Les noms viennent du catalogue de la base, non de l'appelant; on les cite quand même. */
    private static String cite(String identifiant) {
        return '"' + identifiant.replace("\"", "\"\"") + '"';
    }
}
