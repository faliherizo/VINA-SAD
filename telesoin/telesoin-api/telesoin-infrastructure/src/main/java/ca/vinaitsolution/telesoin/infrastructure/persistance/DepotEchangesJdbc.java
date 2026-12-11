package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.antivirus.EtatDAnalyse;
import ca.vinaitsolution.telesoin.domain.communication.echanges.Adresse;
import ca.vinaitsolution.telesoin.domain.communication.echanges.DepotEchanges;
import ca.vinaitsolution.telesoin.domain.communication.echanges.Fil;
import ca.vinaitsolution.telesoin.domain.communication.echanges.FormatDePiece;
import ca.vinaitsolution.telesoin.domain.communication.echanges.MessageDEchange;
import ca.vinaitsolution.telesoin.domain.communication.echanges.NatureDuFil;
import ca.vinaitsolution.telesoin.domain.communication.echanges.Participation;
import ca.vinaitsolution.telesoin.domain.communication.echanges.PieceDEchange;
import ca.vinaitsolution.telesoin.domain.communication.echanges.Reaction;
import ca.vinaitsolution.telesoin.domain.communication.echanges.ReactionPosee;
import ca.vinaitsolution.telesoin.domain.communication.echanges.RoleDansLeFil;
import ca.vinaitsolution.telesoin.domain.communication.echanges.Suppression;
import ca.vinaitsolution.telesoin.domain.communication.echanges.VersionDuTexte;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.Upsert;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Fils d'échanges entre intervenants, messages, accusés et réactions (addenda 1, Q35; ADR-0182, Liquibase 224), en
 * ajout seul : une clôture, un archivage, une suppression et un accusé s'inscrivent une fois dans leur table, à clé
 * primaire; une version ou un geste de réaction s'ajoute; rien ne se réécrit.
 */
@Repository
public class DepotEchangesJdbc implements DepotEchanges {

    private static final String FILS = "select f.identifiant, f.etablissement, f.nature, f.nom, f.equipe_id, f.cree_par, "
            + "f.cree_le, a.archive_le from fil_d_echange f left join archivage_de_fil_d_echange a on a.fil_id = f.identifiant "
            + "where f.etablissement = :etab ";
    private static final String PARTICIPATIONS = "select p.identifiant, p.fil_id, p.compte, p.role, p.partenaire_id, "
            + "p.depuis, f.jusqua from participation_a_un_fil p left join fin_de_participation_a_un_fil f "
            + "on f.participation_id = p.identifiant where p.etablissement = :etab and p.fil_id in (:fils) "
            + "order by p.depuis, p.identifiant";
    private static final String MESSAGES = "select m.identifiant, m.etablissement, m.fil_id, m.auteur, m.prive_a, "
            + "m.repond_a, m.envoye_le, s.supprime_par, s.supprime_le from message_d_echange m "
            + "left join suppression_de_message_d_echange s on s.message_id = m.identifiant where m.etablissement = :etab ";

    private static final Upsert CREER = Upsert.dans("fil_d_echange").colonne("identifiant", ":id")
            .colonne("etablissement", ":etab").colonne("nature", ":nature").colonne("nom", ":nom")
            .colonne("equipe_id", ":equipe").colonne("cree_par", ":par").colonne("cree_le", ":le")
            .surChaqueCle(List.of("identifiant"), List.of("etablissement", "equipe_id")).neRienFaire();
    private static final Upsert CLORE = Upsert.dans("fin_de_participation_a_un_fil").colonne("participation_id", ":id")
            .colonne("etablissement", ":etab").colonne("fil_id", ":fil").colonne("jusqua", ":jusqua")
            .surChaqueCle(List.of("participation_id")).neRienFaire();
    private static final Upsert ARCHIVER = Upsert.dans("archivage_de_fil_d_echange").colonne("fil_id", ":id")
            .colonne("etablissement", ":etab").colonne("archive_par", ":par").colonne("archive_le", ":le")
            .surChaqueCle(List.of("fil_id")).neRienFaire();
    private static final Upsert SUPPRIMER = Upsert.dans("suppression_de_message_d_echange")
            .colonne("message_id", ":message").colonne("etablissement", ":etab").colonne("supprime_par", ":par")
            .colonne("supprime_le", ":le").surChaqueCle(List.of("message_id")).neRienFaire();
    private static final Upsert ACCUSER = Upsert.dans("accuse_de_message_d_echange").colonne("message_id", ":message")
            .colonne("compte", ":compte").colonne("lu", ":lu").colonne("etablissement", ":etab").colonne("fil_id", ":fil")
            .colonne("accuse_le", ":le").surChaqueCle(List.of("message_id", "compte", "lu")).neRienFaire();

    private final NamedParameterJdbcTemplate jdbc;
    private final DialecteSql dialecte;

    public DepotEchangesJdbc(NamedParameterJdbcTemplate jdbc, DialecteSql dialecte) {
        this.jdbc = jdbc;
        this.dialecte = dialecte;
    }

    @Override
    @Transactional
    public void creer(Fil fil) {
        int inscrit = jdbc.update(dialecte.upsert(CREER),
                new MapSqlParameterSource("id", fil.identifiant()).addValue("etab", fil.etablissement().code())
                        .addValue("nature", fil.nature().name()).addValue("nom", fil.nom().orElse(null))
                        .addValue("equipe", fil.equipe().map(IdentifiantEquipe::valeur).orElse(null))
                        .addValue("par", fil.creePar()).addValue("le", utc(fil.creeLe())));
        if (inscrit == 1) {
            fil.participations().forEach(participation -> ajouter(fil.identifiant(), fil.etablissement(), participation));
        }
    }

    @Override
    @Transactional
    public void ajouter(UUID fil, IdentifiantEtablissement etablissement, Participation participation) {
        jdbc.update("insert into participation_a_un_fil (identifiant, etablissement, fil_id, compte, role, "
                        + "partenaire_id, depuis) values (:id, :etab, :fil, :compte, :role, :partenaire, :depuis)",
                new MapSqlParameterSource("id", participation.identifiant()).addValue("etab", etablissement.code())
                        .addValue("fil", fil).addValue("compte", participation.compte())
                        .addValue("role", participation.role().name())
                        .addValue("partenaire", participation.partenaire().orElse(null))
                        .addValue("depuis", utc(participation.depuis())));
        participation.jusqua().ifPresent(fin -> clore(fil, etablissement, participation));
    }

    @Override
    @Transactional
    public void clore(UUID fil, IdentifiantEtablissement etablissement, Participation close) {
        jdbc.update(dialecte.upsert(CLORE),
                new MapSqlParameterSource("id", close.identifiant()).addValue("etab", etablissement.code())
                        .addValue("fil", fil).addValue("jusqua", utc(close.jusqua().orElseThrow())));
    }

    @Override
    @Transactional
    public void archiver(Fil archive, String par) {
        jdbc.update(dialecte.upsert(ARCHIVER),
                new MapSqlParameterSource("id", archive.identifiant()).addValue("etab", archive.etablissement().code())
                        .addValue("par", par).addValue("le", utc(archive.archiveLe().orElseThrow())));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Fil> fil(ContexteAutorisation contexte, UUID identifiant) {
        return fils(contexte, FILS + "and f.identifiant = :id", etab(contexte).addValue("id", identifiant))
                .stream().findFirst();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Fil> filDEquipe(ContexteAutorisation contexte, IdentifiantEquipe equipe) {
        return fils(contexte, FILS + "and f.equipe_id = :equipe", etab(contexte).addValue("equipe", equipe.valeur()))
                .stream().findFirst();
    }

    @Override
    @Transactional(readOnly = true)
    public List<Fil> filsDe(ContexteAutorisation contexte, String compte) {
        return fils(contexte, FILS + "and f.nature <> 'EQUIPE' and exists (select 1 from participation_a_un_fil p "
                        + "where p.fil_id = f.identifiant and p.compte = :compte) order by f.cree_le, f.identifiant",
                etab(contexte).addValue("compte", compte));
    }

    private List<Fil> fils(ContexteAutorisation contexte, String requete, MapSqlParameterSource parametres) {
        List<Fil.Etat> etats = new ArrayList<>();
        Map<UUID, Optional<Instant>> archives = new HashMap<>();
        jdbc.query(requete, parametres, ligne -> {
            Fil.Etat etat = etat(ligne);
            etats.add(etat);
            archives.put(etat.identifiant(), Optional.ofNullable(ligne.getObject("archive_le", LocalDateTime.class))
                    .map(le -> le.toInstant(ZoneOffset.UTC)));
        });
        if (etats.isEmpty()) {
            return List.of();
        }
        Map<UUID, List<Participation>> participations = new HashMap<>();
        jdbc.query(PARTICIPATIONS, etab(contexte).addValue("fils", etats.stream().map(Fil.Etat::identifiant).toList()),
                ligne -> {
                    participations.computeIfAbsent(dialecte.lireUuid(ligne, "fil_id"), cle -> new ArrayList<>())
                            .add(participation(ligne));
                });
        return etats.stream().map(etat -> Fil.reconstituer(etat,
                participations.getOrDefault(etat.identifiant(), List.of()), archives.get(etat.identifiant())))
                .toList();
    }

    private Fil.Etat etat(ResultSet ligne) throws SQLException {
        UUID equipe = dialecte.lireUuid(ligne, "equipe_id");
        return new Fil.Etat(dialecte.lireUuid(ligne, "identifiant"),
                new IdentifiantEtablissement(ligne.getString("etablissement")),
                NatureDuFil.valueOf(ligne.getString("nature")), ligne.getString("nom"),
                Optional.ofNullable(equipe).map(IdentifiantEquipe::new), ligne.getString("cree_par"),
                instant(ligne, "cree_le"));
    }

    private Participation participation(ResultSet ligne) throws SQLException {
        return new Participation(dialecte.lireUuid(ligne, "identifiant"), ligne.getString("compte"),
                RoleDansLeFil.valueOf(ligne.getString("role")),
                Optional.ofNullable(dialecte.lireUuid(ligne, "partenaire_id")), instant(ligne, "depuis"),
                Optional.ofNullable(ligne.getObject("jusqua", LocalDateTime.class)).map(le -> le.toInstant(ZoneOffset.UTC)));
    }

    @Override
    @Transactional
    public void envoyer(MessageDEchange message) {
        jdbc.update("insert into message_d_echange (identifiant, etablissement, fil_id, auteur, prive_a, repond_a, "
                        + "envoye_le) values (:id, :etab, :fil, :auteur, :prive, :repond, :le)",
                new MapSqlParameterSource("id", message.identifiant())
                        .addValue("etab", message.etablissement().code()).addValue("fil", message.fil())
                        .addValue("auteur", message.auteur())
                        .addValue("prive", message.adresse().priveA().orElse(null))
                        .addValue("repond", message.adresse().repondA().orElse(null))
                        .addValue("le", utc(message.envoyeLe())));
        message.versions().forEach(version -> modifier(message, version));
        for (PieceDEchange piece : message.pieces()) {
            jdbc.update("insert into piece_d_echange (identifiant, etablissement, message_id, nom, format, taille, "
                            + "empreinte, verdict_antivirus) values (:id, :etab, :message, :nom, :format, :taille, "
                            + ":empreinte, :analyse)",
                    new MapSqlParameterSource("id", piece.identifiant())
                            .addValue("etab", message.etablissement().code())
                            .addValue("message", message.identifiant()).addValue("nom", piece.nom())
                            .addValue("format", piece.format().name()).addValue("taille", piece.taille())
                            .addValue("empreinte", piece.empreinte()).addValue("analyse", piece.analyse().name()));
        }
        message.suppression().ifPresent(suppression -> supprimer(message, suppression));
    }

    @Override
    @Transactional
    public void modifier(MessageDEchange message, VersionDuTexte version) {
        jdbc.update("insert into version_de_message_d_echange (message_id, numero, etablissement, texte, ecrite_le) "
                        + "values (:message, :numero, :etab, :texte, :le)",
                new MapSqlParameterSource("message", message.identifiant()).addValue("numero", version.numero())
                        .addValue("etab", message.etablissement().code()).addValue("texte", version.texte())
                        .addValue("le", utc(version.ecriteLe())));
    }

    @Override
    @Transactional
    public void supprimer(MessageDEchange message, Suppression suppression) {
        jdbc.update(dialecte.upsert(SUPPRIMER),
                new MapSqlParameterSource("message", message.identifiant())
                        .addValue("etab", message.etablissement().code()).addValue("par", suppression.par())
                        .addValue("le", utc(suppression.le())));
    }

    @Override
    @Transactional(readOnly = true)
    public List<MessageDEchange> messages(ContexteAutorisation contexte, UUID fil) {
        return messages(contexte, MESSAGES + "and m.fil_id = :fil order by m.envoye_le, m.identifiant",
                etab(contexte).addValue("fil", fil));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<MessageDEchange> message(ContexteAutorisation contexte, UUID identifiant) {
        return messages(contexte, MESSAGES + "and m.identifiant = :id", etab(contexte).addValue("id", identifiant))
                .stream().findFirst();
    }

    private List<MessageDEchange> messages(ContexteAutorisation contexte, String requete,
                                           MapSqlParameterSource parametres) {
        List<LigneDeMessage> lignes = jdbc.query(requete, parametres, (ligne, rang) -> ligneDeMessage(ligne));
        if (lignes.isEmpty()) {
            return List.of();
        }
        MapSqlParameterSource cles = etab(contexte).addValue("messages",
                lignes.stream().map(ligne -> ligne.identite().identifiant()).toList());
        Map<UUID, List<VersionDuTexte>> versions = new HashMap<>();
        jdbc.query("select message_id, numero, texte, ecrite_le from version_de_message_d_echange where "
                + "etablissement = :etab and message_id in (:messages) order by numero", cles, ligne -> {
                    versions.computeIfAbsent(dialecte.lireUuid(ligne, "message_id"), cle -> new ArrayList<>())
                            .add(new VersionDuTexte(ligne.getInt("numero"), ligne.getString("texte"),
                                    instant(ligne, "ecrite_le")));
                });
        Map<UUID, List<PieceDEchange>> pieces = new HashMap<>();
        jdbc.query("select identifiant, message_id, nom, format, taille, empreinte, verdict_antivirus from piece_d_echange "
                + "where etablissement = :etab and message_id in (:messages) order by nom, identifiant", cles, ligne -> {
                    pieces.computeIfAbsent(dialecte.lireUuid(ligne, "message_id"), cle -> new ArrayList<>())
                            .add(new PieceDEchange(dialecte.lireUuid(ligne, "identifiant"), ligne.getString("nom"),
                                    FormatDePiece.valueOf(ligne.getString("format")), ligne.getLong("taille"),
                                    ligne.getString("empreinte"), EtatDAnalyse.valueOf(ligne.getString("verdict_antivirus"))));
                });
        return lignes.stream().map(ligne -> MessageDEchange.reconstituer(ligne.identite(), ligne.adresse(),
                versions.getOrDefault(ligne.identite().identifiant(), List.of()),
                pieces.getOrDefault(ligne.identite().identifiant(), List.of()), ligne.suppression())).toList();
    }

    private record LigneDeMessage(MessageDEchange.Identite identite, Adresse adresse,
                                  Optional<Suppression> suppression) {
    }

    private LigneDeMessage ligneDeMessage(ResultSet ligne) throws SQLException {
        String supprimePar = ligne.getString("supprime_par");
        return new LigneDeMessage(new MessageDEchange.Identite(dialecte.lireUuid(ligne, "identifiant"),
                dialecte.lireUuid(ligne, "fil_id"), new IdentifiantEtablissement(ligne.getString("etablissement")),
                ligne.getString("auteur"), instant(ligne, "envoye_le")),
                new Adresse(Optional.ofNullable(ligne.getString("prive_a")),
                        Optional.ofNullable(dialecte.lireUuid(ligne, "repond_a"))),
                supprimePar == null ? Optional.empty()
                        : Optional.of(new Suppression(supprimePar, instant(ligne, "supprime_le"))));
    }

    @Override
    @Transactional
    public void accuser(Accuse accuse) {
        jdbc.update(dialecte.upsert(ACCUSER),
                new MapSqlParameterSource("message", accuse.message()).addValue("compte", accuse.compte())
                        .addValue("lu", accuse.lu()).addValue("etab", accuse.etablissement().code())
                        .addValue("fil", accuse.fil()).addValue("le", utc(accuse.le())));
    }

    @Override
    @Transactional(readOnly = true)
    public List<Accuse> accuses(ContexteAutorisation contexte, Set<UUID> fils) {
        if (fils.isEmpty()) {
            return List.of();
        }
        return jdbc.query("select message_id, compte, lu, etablissement, fil_id, accuse_le from "
                        + "accuse_de_message_d_echange where etablissement = :etab and fil_id in (:fils)",
                etab(contexte).addValue("fils", List.copyOf(fils)), (ligne, rang) -> new Accuse(
                        new IdentifiantEtablissement(ligne.getString("etablissement")),
                        dialecte.lireUuid(ligne, "fil_id"), dialecte.lireUuid(ligne, "message_id"),
                        ligne.getString("compte"), ligne.getBoolean("lu"), instant(ligne, "accuse_le")));
    }

    @Override
    @Transactional
    public void reagir(GesteDeReaction geste) {
        jdbc.update("insert into reaction_a_un_echange (identifiant, etablissement, fil_id, message_id, compte, "
                        + "reaction, posee, geste_le) values (:id, :etab, :fil, :message, :compte, :reaction, :posee, :le)",
                new MapSqlParameterSource("id", geste.identifiant()).addValue("etab", geste.etablissement().code())
                        .addValue("fil", geste.fil()).addValue("message", geste.reaction().message())
                        .addValue("compte", geste.reaction().compte())
                        .addValue("reaction", geste.reaction().reaction().name()).addValue("posee", geste.posee())
                        .addValue("le", utc(geste.le())));
    }

    /**
     * La réaction en vigueur est le dernier geste de chaque compte sur chaque message, pour chaque réaction : le premier
     * de sa partition par geste décroissant ({@code row_number}, commun aux SGBD, au lieu de {@code distinct on}).
     */
    @Override
    @Transactional(readOnly = true)
    public List<ReactionPosee> reactions(ContexteAutorisation contexte, Set<UUID> fils) {
        if (fils.isEmpty()) {
            return List.of();
        }
        return jdbc.query("select message_id, compte, reaction from (select message_id, compte, reaction, posee, "
                        + "geste_le, row_number() over (partition by message_id, compte, reaction order by geste_le desc) "
                        + "as recence from reaction_a_un_echange where etablissement = :etab and fil_id in (:fils)) dernier "
                        + "where recence = 1 and posee = :oui order by geste_le",
                etab(contexte).addValue("fils", List.copyOf(fils)).addValue("oui", true), (ligne, rang) -> new ReactionPosee(
                        dialecte.lireUuid(ligne, "message_id"), ligne.getString("compte"),
                        Reaction.valueOf(ligne.getString("reaction"))));
    }

    private static MapSqlParameterSource etab(ContexteAutorisation contexte) {
        return new MapSqlParameterSource("etab", contexte.etablissement().code());
    }

    private static LocalDateTime utc(Instant instant) {
        return LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
    }

    private static Instant instant(ResultSet ligne, String colonne) throws SQLException {
        return ligne.getObject(colonne, LocalDateTime.class).toInstant(ZoneOffset.UTC);
    }
}
