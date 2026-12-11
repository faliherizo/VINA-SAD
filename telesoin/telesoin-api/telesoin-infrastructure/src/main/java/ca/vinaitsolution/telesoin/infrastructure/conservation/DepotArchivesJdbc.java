package ca.vinaitsolution.telesoin.infrastructure.conservation;

import ca.vinaitsolution.telesoin.domain.conservation.ConditionsDeLArchive;
import ca.vinaitsolution.telesoin.domain.conservation.DepotArchives;
import ca.vinaitsolution.telesoin.domain.conservation.DossierArchive;
import ca.vinaitsolution.telesoin.domain.conservation.DureeDeConservation;
import ca.vinaitsolution.telesoin.domain.conservation.LieuDArchivage;
import ca.vinaitsolution.telesoin.domain.conservation.PaquetScelle;
import ca.vinaitsolution.telesoin.domain.donnees.Consignation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Registre des dossiers archivés (Liquibase 132 et 186; ADR-0092, ADR-0138), en ajout seul : ce dépôt n'écrit que des insertions,
 * et la base refuse toute modification ou suppression hors des destructions consignées.
 */
@Repository
public class DepotArchivesJdbc implements DepotArchives {

    private static final String COLONNES = "select identifiant, etablissement, usager_id, proposition, rang, "
            + "nom_du_fichier, format, taille, empreinte, chiffre_pour, archive_par, archive_le, duree_mois, "
            + "permanente, conserver_jusqu_au, lieu, destination from element_archive ";

    private final JdbcClient jdbc;
    private final DialecteSql dialecte;

    public DepotArchivesJdbc(JdbcClient jdbc, DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void archiver(DossierArchive archive) {
        Consignation consignation = archive.consignation();
        PaquetScelle paquet = archive.paquet();
        try {
            Optional<ConditionsDeLArchive> conditions = archive.conditions();
            jdbc.sql("insert into element_archive (identifiant, etablissement, usager_id, proposition, rang, "
                            + "nom_du_fichier, format, taille, empreinte, chiffre_pour, archive_par, archive_le, "
                            + "duree_mois, permanente, conserver_jusqu_au, lieu, destination) "
                            + "values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)")
                    .params(paquet.identifiant(), consignation.etablissement().code(), archive.usager(),
                            archive.proposition(), archive.rang(), paquet.nomDuFichier(), paquet.format(),
                            paquet.taille(), paquet.empreinte(), paquet.chiffrePour().orElse(null),
                            consignation.par(), Horodatages.versBase(consignation.a()),
                            conditions.map(conservee -> conservee.duree().mois()).orElse(null),
                            conditions.map(conservee -> conservee.duree().permanente()).orElse(null),
                            conditions.flatMap(ConditionsDeLArchive::conserverJusquAu).orElse(null),
                            conditions.map(conservee -> conservee.lieu().name()).orElse(null),
                            conditions.flatMap(ConditionsDeLArchive::destination).orElse(null))
                    .update();
        } catch (DuplicateKeyException dejaArchive) {
            throw new RegleMetierViolee("refus.infrastructure.conservation.dossier-usager-deja-archive",
                    "Le dossier de cet usager est déjà archivé.");
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<DossierArchive> de(IdentifiantEtablissement etablissement, UUID usager) {
        return jdbc.sql(COLONNES + "where etablissement = ? and usager_id = ?")
                .params(etablissement.code(), usager).query(this::versDomaine).optional();
    }

    @Override
    @Transactional(readOnly = true)
    public List<DossierArchive> de(IdentifiantEtablissement etablissement) {
        return jdbc.sql(COLONNES + "where etablissement = ? order by archive_le desc, identifiant")
                .params(etablissement.code()).query(this::versDomaine).list();
    }

    @Override
    @Transactional(readOnly = true)
    public boolean estArchive(IdentifiantEtablissement etablissement, IdentifiantUsager usager) {
        return jdbc.sql("select count(*) from element_archive where etablissement = ? and usager_id = ?")
                .params(etablissement.code(), usager.valeur()).query(Long.class).single() > 0;
    }

    @Override
    @Transactional(readOnly = true)
    public Set<IdentifiantUsager> archives(IdentifiantEtablissement etablissement) {
        return jdbc.sql("select usager_id from element_archive where etablissement = ?")
                .params(etablissement.code()).query((ligne, rang) -> dialecte.lireUuid(ligne, "usager_id")).list()
                .stream()
                .map(IdentifiantUsager::new).collect(Collectors.toUnmodifiableSet());
    }

    private DossierArchive versDomaine(ResultSet ligne, int rang) throws SQLException {
        UUID identifiant = dialecte.lireUuid(ligne, "identifiant");
        return new DossierArchive(new Consignation(identifiant,
                new IdentifiantEtablissement(ligne.getString("etablissement")), ligne.getString("archive_par"),
                Horodatages.depuisBase(ligne, "archive_le")), dialecte.lireUuid(ligne, "usager_id"),
                dialecte.lireUuid(ligne, "proposition"), ligne.getInt("rang"),
                new PaquetScelle(identifiant, ligne.getString("nom_du_fichier"), ligne.getString("format"),
                        ligne.getLong("taille"), ligne.getString("empreinte"),
                        Optional.ofNullable(ligne.getString("chiffre_pour"))), conditions(ligne));
    }

    /** Les conditions de l'archive; absentes pour une archive scellée avant le réglage (Liquibase 186). */
    private static Optional<ConditionsDeLArchive> conditions(ResultSet ligne) throws SQLException {
        String lieu = ligne.getString("lieu");
        if (lieu == null) {
            return Optional.empty();
        }
        Integer mois = ligne.getObject("duree_mois", Integer.class);
        DureeDeConservation duree = mois == null ? DureeDeConservation.conservationPermanente()
                : DureeDeConservation.enMois(mois);
        return Optional.of(new ConditionsDeLArchive(duree,
                Optional.ofNullable(ligne.getObject("conserver_jusqu_au", LocalDate.class)),
                LieuDArchivage.valueOf(lieu), Optional.ofNullable(ligne.getString("destination"))));
    }
}
