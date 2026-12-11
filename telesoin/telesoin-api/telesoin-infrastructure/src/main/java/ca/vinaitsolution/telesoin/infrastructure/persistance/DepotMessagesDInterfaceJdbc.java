package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.interfacage.BilanDeFlux;
import ca.vinaitsolution.telesoin.domain.interfacage.CodeDAccuse;
import ca.vinaitsolution.telesoin.domain.interfacage.CodeDErreurHl7;
import ca.vinaitsolution.telesoin.domain.interfacage.DepotMessagesDInterface;
import ca.vinaitsolution.telesoin.domain.interfacage.DirectionDeMessage;
import ca.vinaitsolution.telesoin.domain.interfacage.MessageDInterface;
import ca.vinaitsolution.telesoin.domain.interfacage.StatutDeMessage;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.Upsert;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Le journal des messages d'interface (critères 19.4, 19.5 et 19.12, ADR-0063, Liquibase 107), en ajout seul : la
 * provenance est unique en base, et une consignation concurrente du même message est écartée sans erreur — le perdant
 * de la course le sait, et devient un doublon.
 */
@Repository
public class DepotMessagesDInterfaceJdbc implements DepotMessagesDInterface {

    private static final Upsert CONSIGNER = Upsert.dans("message_d_interface").colonne("identifiant", ":message")
            .colonne("etablissement", ":etablissement").colonne("flux", ":flux").colonne("direction", ":direction")
            .colonne("source", ":source").colonne("type_de_message", ":type").colonne("identifiant_de_message", ":id")
            .colonne("version", ":version").colonne("date_du_message", ":date").colonne("recu_le", ":recu")
            .colonne("empreinte", ":empreinte").colonne("contenu", ":contenu")
            .surLaContrainte("uq_message_d_interface_provenance", "etablissement", "flux", "source",
                    "identifiant_de_message")
            .neRienFaire();
    private static final String MESSAGES = "select m.identifiant, m.etablissement, m.flux, m.direction, m.source, "
            + "m.type_de_message, m.identifiant_de_message, m.version, m.date_du_message, m.recu_le, m.empreinte "
            + "from message_d_interface m where m.etablissement = :etablissement ";

    private final NamedParameterJdbcTemplate jdbc;
    private final DialecteSql dialecte;
    /** Le dernier statut d'un message hors doublons, en sous-requête bornée par le dialecte. */
    private final String statutCourant;
    private final String bilan;

    public DepotMessagesDInterfaceJdbc(NamedParameterJdbcTemplate jdbc, DialecteSql dialecte) {
        this.jdbc = jdbc;
        this.dialecte = dialecte;
        this.statutCourant = "(select t.statut from traitement_de_message t where t.message_id = m.identifiant and "
                + "t.statut <> 'DOUBLON' order by t.rang desc " + dialecte.limiter("1") + ")";
        this.bilan = bilan(statutCourant);
    }

    /*
     * Agrégats filtrés et durée en époque (« filter », « extract(epoch …) ») : propres à PostgreSQL, portés avec le
     * module sur SQL Server au lot g (inventaire 19).
     */
    private static String bilan(String statutCourant) {
        return "with courant as (select m.flux, m.direction, m.recu_le, m.date_du_message, "
                + statutCourant + " as statut, (select count(*) from traitement_de_message t where t.message_id = "
                + "m.identifiant and t.statut = 'DOUBLON') as doublons, (select count(*) from traitement_de_message t "
                + "where t.message_id = m.identifiant and t.statut <> 'DOUBLON') - 1 as reprises "
                + "from message_d_interface m where m.etablissement = :etablissement and m.recu_le >= :du "
                + "and m.recu_le <= :au) "
                + "select flux, min(direction) as direction, count(*) as recus, "
                + "count(*) filter (where statut = 'TRAITE') as traites, "
                + "count(*) filter (where statut = 'EN_ERREUR') as en_erreur, "
                + "count(*) filter (where statut = 'REJETE') as rejetes, sum(doublons) as doublons, "
                + "sum(reprises) as reprises, "
                + "round(avg(extract(epoch from (recu_le - date_du_message)) * 1000) filter (where date_du_message "
                + "is not null and recu_le >= date_du_message)) as delai_moyen, "
                + "round(max(extract(epoch from (recu_le - date_du_message)) * 1000) filter (where date_du_message "
                + "is not null and recu_le >= date_du_message)) as delai_maximal, max(recu_le) as dernier "
                + "from courant group by flux order by flux";
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<MessageDInterface> parProvenance(ContexteAutorisation contexte, String flux, String source,
                                                     String identifiantDeMessage) {
        return premier(contexte, "and m.flux = :flux and m.source = :source and m.identifiant_de_message = :id",
                new MapSqlParameterSource("flux", flux).addValue("source", source).addValue("id", identifiantDeMessage));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<MessageDInterface> parIdentifiant(ContexteAutorisation contexte, UUID identifiant) {
        return premier(contexte, "and m.identifiant = :message", new MapSqlParameterSource("message", identifiant));
    }

    @Override
    @Transactional
    public boolean consigner(MessageDInterface message, byte[] contenuChiffre) {
        MessageDInterface.Provenance provenance = message.provenance();
        int inseres = jdbc.update(dialecte.upsert(CONSIGNER),
                new MapSqlParameterSource("message", message.identifiant())
                        .addValue("etablissement", message.etablissement().code()).addValue("flux", message.flux())
                        .addValue("direction", message.direction().name()).addValue("source", provenance.source())
                        .addValue("type", provenance.type()).addValue("id", provenance.identifiantDeMessage())
                        .addValue("version", provenance.version())
                        .addValue("date", provenance.dateDuMessage().map(DepotMessagesDInterfaceJdbc::utc).orElse(null))
                        .addValue("recu", utc(message.recuLe())).addValue("empreinte", message.empreinte())
                        .addValue("contenu", contenuChiffre));
        if (inseres == 0) {
            return false;
        }
        inserer(message, 1);
        return true;
    }

    @Override
    @Transactional
    public void ajouter(MessageDInterface message) {
        inserer(message, message.traitements().size());
    }

    private void inserer(MessageDInterface message, int rang) {
        MessageDInterface.Traitement traitement = message.traitements().get(rang - 1);
        jdbc.update("insert into traitement_de_message (message_id, rang, etablissement, statut, accuse, code_d_erreur, "
                        + "segment, description, par, le) values (:message, :rang, :etablissement, :statut, :accuse, "
                        + ":code, :segment, :description, :par, :le)",
                new MapSqlParameterSource("message", message.identifiant()).addValue("rang", rang)
                        .addValue("etablissement", message.etablissement().code())
                        .addValue("statut", traitement.statut().name()).addValue("accuse", traitement.accuse().name())
                        .addValue("code", traitement.code().map(CodeDErreurHl7::code).orElse(null))
                        .addValue("segment", traitement.segment()).addValue("description", traitement.description())
                        .addValue("par", traitement.par()).addValue("le", utc(traitement.le())));
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] contenu(ContexteAutorisation contexte, UUID identifiant) {
        return jdbc.queryForObject("select contenu from message_d_interface where identifiant = :message "
                        + "and etablissement = :etablissement", new MapSqlParameterSource("message", identifiant)
                        .addValue("etablissement", contexte.etablissement().code()), byte[].class);
    }

    @Override
    @Transactional(readOnly = true)
    public List<MessageDInterface> rechercher(ContexteAutorisation contexte, Recherche recherche) {
        MapSqlParameterSource parametres = new MapSqlParameterSource("du", utc(recherche.du()))
                .addValue("au", utc(recherche.au())).addValue("limite", recherche.limite());
        StringBuilder filtre = new StringBuilder("and m.recu_le >= :du and m.recu_le <= :au ");
        recherche.flux().ifPresent(flux -> {
            filtre.append("and m.flux = :flux ");
            parametres.addValue("flux", flux);
        });
        recherche.statut().ifPresent(statut -> {
            filtre.append("and ").append(statutCourant).append(" = :statut ");
            parametres.addValue("statut", statut.name());
        });
        return lire(contexte, filtre + "order by m.recu_le desc, m.identifiant " + dialecte.limiter(":limite"), parametres);
    }

    @Override
    @Transactional(readOnly = true)
    public List<BilanDeFlux> bilan(ContexteAutorisation contexte, Instant du, Instant au) {
        return jdbc.query(bilan, new MapSqlParameterSource("etablissement", contexte.etablissement().code())
                .addValue("du", utc(du)).addValue("au", utc(au)), (ligne, rang) -> new BilanDeFlux(
                ligne.getString("flux"), DirectionDeMessage.valueOf(ligne.getString("direction")),
                ligne.getLong("recus"), ligne.getLong("traites"), ligne.getLong("en_erreur"), ligne.getLong("rejetes"),
                ligne.getLong("doublons"), ligne.getLong("reprises"), longOuRien(ligne, "delai_moyen"),
                longOuRien(ligne, "delai_maximal"),
                Optional.of(ligne.getObject("dernier", LocalDateTime.class).toInstant(ZoneOffset.UTC))));
    }

    private Optional<MessageDInterface> premier(ContexteAutorisation contexte, String filtre,
                                                MapSqlParameterSource parametres) {
        return lire(contexte, filtre, parametres).stream().findFirst();
    }

    private List<MessageDInterface> lire(ContexteAutorisation contexte, String filtre,
                                         MapSqlParameterSource parametres) {
        parametres.addValue("etablissement", contexte.etablissement().code());
        List<Ligne> lignes = jdbc.query(MESSAGES + filtre, parametres, this::ligne);
        if (lignes.isEmpty()) {
            return List.of();
        }
        Map<UUID, List<MessageDInterface.Traitement>> traitements = jdbc.query("select message_id, statut, accuse, "
                        + "code_d_erreur, segment, description, par, le from traitement_de_message "
                        + "where message_id in (:messages) and etablissement = :etablissement order by message_id, rang",
                new MapSqlParameterSource("messages", lignes.stream().map(Ligne::identifiant).toList())
                        .addValue("etablissement", contexte.etablissement().code()),
                (ligne, rang) -> Map.entry(dialecte.lireUuid(ligne, "message_id"), traitement(ligne)))
                .stream().collect(Collectors.groupingBy(Map.Entry::getKey, LinkedHashMap::new,
                        Collectors.mapping(Map.Entry::getValue, Collectors.toList())));
        return lignes.stream().map(ligne -> ligne.message(traitements.get(ligne.identifiant()))).toList();
    }

    /** Un message lu, avant ses traitements. */
    private record Ligne(UUID identifiant, IdentifiantEtablissement etablissement, String flux,
                         DirectionDeMessage direction, MessageDInterface.Provenance provenance, Instant recuLe,
                         String empreinte) {

        MessageDInterface message(List<MessageDInterface.Traitement> traitements) {
            return new MessageDInterface(identifiant, etablissement, flux, direction, provenance, recuLe, empreinte,
                    traitements);
        }
    }

    private Ligne ligne(ResultSet ligne, int rang) throws SQLException {
        LocalDateTime date = ligne.getObject("date_du_message", LocalDateTime.class);
        return new Ligne(dialecte.lireUuid(ligne, "identifiant"),
                new IdentifiantEtablissement(ligne.getString("etablissement")), ligne.getString("flux"),
                DirectionDeMessage.valueOf(ligne.getString("direction")),
                new MessageDInterface.Provenance(ligne.getString("source"), ligne.getString("type_de_message"),
                        ligne.getString("identifiant_de_message"), ligne.getString("version"),
                        Optional.ofNullable(date).map(lue -> lue.toInstant(ZoneOffset.UTC))),
                ligne.getObject("recu_le", LocalDateTime.class).toInstant(ZoneOffset.UTC), ligne.getString("empreinte"));
    }

    private static MessageDInterface.Traitement traitement(ResultSet ligne) throws SQLException {
        String code = ligne.getString("code_d_erreur");
        return new MessageDInterface.Traitement(StatutDeMessage.valueOf(ligne.getString("statut")),
                CodeDAccuse.valueOf(ligne.getString("accuse")),
                Arrays.stream(CodeDErreurHl7.values()).filter(connu -> connu.code().equals(code)).findFirst(),
                ligne.getString("segment"), ligne.getString("description"), ligne.getString("par"),
                ligne.getObject("le", LocalDateTime.class).toInstant(ZoneOffset.UTC));
    }

    private static Optional<Long> longOuRien(ResultSet ligne, String colonne) throws SQLException {
        long valeur = ligne.getLong(colonne);
        return ligne.wasNull() ? Optional.empty() : Optional.of(valeur);
    }

    private static LocalDateTime utc(Instant instant) {
        return LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
    }
}
