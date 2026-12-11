package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.donnees.CibleDeLaDestruction;
import ca.vinaitsolution.telesoin.domain.donnees.Conservation;
import ca.vinaitsolution.telesoin.domain.donnees.Consignation;
import ca.vinaitsolution.telesoin.domain.donnees.DepotDestructions;
import ca.vinaitsolution.telesoin.domain.donnees.Effacement;
import ca.vinaitsolution.telesoin.domain.donnees.InstructionDeDestruction;
import ca.vinaitsolution.telesoin.domain.donnees.JournalDEffacement;
import ca.vinaitsolution.telesoin.domain.donnees.OperationDEffacement;
import ca.vinaitsolution.telesoin.domain.donnees.PorteeDeLaDestruction;
import ca.vinaitsolution.telesoin.domain.donnees.SortDesSessions;
import ca.vinaitsolution.telesoin.domain.donnees.TermesDeLInstruction;
import ca.vinaitsolution.telesoin.domain.journal.Empreinte;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Registre des instructions de destruction et des journaux d'effacement (Liquibase 051), en ajout
 * seul : ni mise à jour ni suppression — la base le refuse d'ailleurs elle-même.
 */
@Repository
public class DepotDestructionsJdbc implements DepotDestructions {

    private static final String INSTRUCTIONS = "select identifiant, etablissement, portee, usager, donnee_par, recue_le, "
            + "echeance, consignee_par, consignee_a from instruction_destruction ";
    private static final String ORDRE = " order by consignee_a desc, identifiant";
    private static final String EFFACEE = "EFFACEE";

    private final JdbcClient jdbc;
    private final DialecteSql dialecte;

    public DepotDestructionsJdbc(JdbcClient jdbc, DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void consigner(InstructionDeDestruction instruction) {
        Consignation consignation = instruction.consignation();
        TermesDeLInstruction termes = instruction.termes();
        jdbc.sql("insert into instruction_destruction (identifiant, etablissement, portee, usager, donnee_par, recue_le, "
                        + "echeance, consignee_par, consignee_a) values (?, ?, ?, ?, ?, ?, ?, ?, ?)")
                .params(consignation.identifiant(), consignation.etablissement().code(), termes.cible().portee().name(),
                        termes.cible().usager().orElse(null), termes.donneePar(), termes.recueLe(), termes.echeance(),
                        consignation.par(), utc(consignation.a()))
                .update();
        // ADR-0091 : la base n'ouvre les verrous d'une pièce jointe qu'à l'instruction qui la nomme ici.
        for (UUID piece : termes.cible().pieces()) {
            jdbc.sql("insert into piece_visee_par_destruction (instruction, piece_id, etablissement, usager) "
                            + "values (?, ?, ?, ?)")
                    .params(consignation.identifiant(), piece, consignation.etablissement().code(),
                            termes.cible().usager().orElseThrow())
                    .update();
        }
    }

    @Override
    @Transactional
    public void inscrire(JournalDEffacement journal) {
        Consignation instruction = journal.instruction().consignation();
        Effacement effacement = journal.effacement();
        jdbc.sql("insert into journal_effacement (instruction, etablissement, executee_par, debut, fin, methode, "
                        + "conserver_jusqu_au, fuseau, sessions) values (?, ?, ?, ?, ?, ?, ?, ?, ?)")
                .params(instruction.identifiant(), instruction.etablissement().code(), journal.executeePar(),
                        utc(effacement.debut()), utc(effacement.fin()), JournalDEffacement.METHODE, journal.conserverJusquAu(),
                        journal.fuseau().getId(), journal.sessions().name())
                .update();
        String insertion = "insert into journal_effacement_table (instruction, etablissement, nom_table, sort, lignes, "
                + "empreinte, restantes, motif) values (?, ?, ?, ?, ?, ?, ?, ?)";
        for (OperationDEffacement operation : effacement.operations()) {
            jdbc.sql(insertion).params(instruction.identifiant(), instruction.etablissement().code(), operation.table(),
                    EFFACEE, operation.lignes(), operation.empreinte().valeur(), operation.restantes(), null).update();
        }
        for (Conservation conservation : effacement.conservations()) {
            jdbc.sql(insertion).params(instruction.identifiant(), instruction.etablissement().code(), conservation.table(),
                    "CONSERVEE", null, null, null, conservation.motif()).update();
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<InstructionDeDestruction> de(IdentifiantEtablissement etablissement) {
        return jdbc.sql(INSTRUCTIONS + "where etablissement = ?" + ORDRE).param(etablissement.code())
                .query(this::versInstruction).list();
    }

    @Override
    @Transactional(readOnly = true)
    public List<InstructionDeDestruction> toutes() {
        return jdbc.sql(INSTRUCTIONS + ORDRE).query(this::versInstruction).list();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<InstructionDeDestruction> instruction(IdentifiantEtablissement etablissement, UUID identifiant) {
        return jdbc.sql(INSTRUCTIONS + "where etablissement = ? and identifiant = ?")
                .params(etablissement.code(), identifiant)
                .query(this::versInstruction).optional();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<JournalDEffacement> journal(InstructionDeDestruction instruction) {
        UUID identifiant = instruction.consignation().identifiant();
        List<OperationDEffacement> operations = new ArrayList<>();
        List<Conservation> conservations = new ArrayList<>();
        jdbc.sql("select nom_table, sort, lignes, empreinte, restantes, motif from journal_effacement_table "
                        + "where instruction = ? order by nom_table")
                .param(identifiant)
                .query(ligne -> {
                    if (EFFACEE.equals(ligne.getString("sort"))) {
                        operations.add(new OperationDEffacement(ligne.getString("nom_table"), ligne.getLong("lignes"),
                                new Empreinte(ligne.getString("empreinte")), ligne.getLong("restantes")));
                    } else {
                        conservations.add(new Conservation(ligne.getString("nom_table"), ligne.getString("motif")));
                    }
                });
        return jdbc.sql("select executee_par, debut, fin, conserver_jusqu_au, fuseau, sessions from journal_effacement "
                        + "where instruction = ?")
                .param(identifiant)
                .query((ligne, rang) -> new JournalDEffacement(instruction, ligne.getString("executee_par"),
                        new Effacement(operations, conservations, instant(ligne, "debut"), instant(ligne, "fin")),
                        ligne.getObject("conserver_jusqu_au", LocalDate.class), ZoneId.of(ligne.getString("fuseau")),
                        SortDesSessions.valueOf(ligne.getString("sessions"))))
                .optional();
    }

    private InstructionDeDestruction versInstruction(ResultSet ligne, int rang) throws SQLException {
        IdentifiantEtablissement etablissement = new IdentifiantEtablissement(ligne.getString("etablissement"));
        UUID identifiant = dialecte.lireUuid(ligne, "identifiant");
        UUID usager = dialecte.lireUuid(ligne, "usager");
        CibleDeLaDestruction cible = switch (PorteeDeLaDestruction.valueOf(ligne.getString("portee"))) {
            case USAGER -> CibleDeLaDestruction.usager(usager);
            case ETABLISSEMENT -> CibleDeLaDestruction.etablissement();
            case PIECES_JOINTES -> CibleDeLaDestruction.piecesJointes(usager, new HashSet<>(jdbc.sql(
                    "select piece_id from piece_visee_par_destruction where instruction = ?")
                    .param(identifiant).query((piece, n) -> dialecte.lireUuid(piece, "piece_id"))
                    .list()));
        };
        return new InstructionDeDestruction(
                new Consignation(identifiant, etablissement,
                        ligne.getString("consignee_par"), instant(ligne, "consignee_a")),
                new TermesDeLInstruction(cible, ligne.getString("donnee_par"), ligne.getObject("recue_le", LocalDate.class),
                        ligne.getObject("echeance", LocalDate.class)));
    }

    private static LocalDateTime utc(Instant instant) {
        return LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
    }

    private static Instant instant(ResultSet ligne, String colonne) throws SQLException {
        return ligne.getObject(colonne, LocalDateTime.class).toInstant(ZoneOffset.UTC);
    }
}
