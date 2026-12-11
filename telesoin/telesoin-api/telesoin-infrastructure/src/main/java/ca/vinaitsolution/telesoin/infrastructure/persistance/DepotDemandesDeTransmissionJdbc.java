package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.donnees.Consignation;
import ca.vinaitsolution.telesoin.domain.donnees.DemandeDeTransmission;
import ca.vinaitsolution.telesoin.domain.donnees.DepotDemandesDeTransmission;
import ca.vinaitsolution.telesoin.domain.donnees.Remise;
import ca.vinaitsolution.telesoin.domain.donnees.TermesDeLaDemande;
import ca.vinaitsolution.telesoin.domain.journal.Empreinte;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Registre des demandes de transmission (FONC-S04). Les termes d'une demande ne changent jamais
 * après sa consignation; seule la remise s'y inscrit, une fois, et la base refuse une remise
 * partielle (contrainte {@code ck_demande_remise_complete}).
 */
@Repository
public class DepotDemandesDeTransmissionJdbc implements DepotDemandesDeTransmission {

    private static final String COLONNES = "id, etablissement, objet, recue_le, echeance, consignee_par, "
            + "consignee_a, paquet_remis, remise_a, empreinte_remise";

    private final JdbcClient jdbc;
    private final DialecteSql dialecte;

    public DepotDemandesDeTransmissionJdbc(JdbcClient jdbc, DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void enregistrer(DemandeDeTransmission demande) {
        Consignation consignation = demande.consignation();
        Optional<Remise> remise = demande.remise();
        int remises = jdbc.sql("""
                        update demande_de_transmission set paquet_remis = ?, remise_a = ?, empreinte_remise = ?
                        where id = ? and etablissement = ? and paquet_remis is null
                        """)
                .params(remise.map(Remise::paquet).orElse(null),
                        remise.map(faite -> utc(faite.remiseA())).orElse(null),
                        remise.map(faite -> faite.empreinte().valeur()).orElse(null),
                        consignation.identifiant(), consignation.etablissement().code())
                .update();
        if (remises == 0) {
            TermesDeLaDemande termes = demande.termes();
            jdbc.sql("insert into demande_de_transmission (id, etablissement, objet, recue_le, echeance, "
                            + "consignee_par, consignee_a) values (?, ?, ?, ?, ?, ?, ?)")
                    .params(consignation.identifiant(), consignation.etablissement().code(), termes.objet(),
                            termes.recueLe(), termes.echeance(), consignation.par(), utc(consignation.a()))
                    .update();
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<DemandeDeTransmission> trouver(IdentifiantEtablissement etablissement, UUID identifiant) {
        return jdbc.sql("select " + COLONNES + " from demande_de_transmission where etablissement = ? and id = ?")
                .params(etablissement.code(), identifiant)
                .query(this::versDomaine)
                .optional();
    }

    @Override
    @Transactional(readOnly = true)
    public List<DemandeDeTransmission> lister(IdentifiantEtablissement etablissement) {
        return jdbc.sql("select " + COLONNES + " from demande_de_transmission where etablissement = ? "
                        + "order by recue_le desc, consignee_a desc")
                .param(etablissement.code())
                .query(this::versDomaine)
                .list();
    }

    private DemandeDeTransmission versDomaine(ResultSet ligne, int rang) throws SQLException {
        UUID paquet = dialecte.lireUuid(ligne, "paquet_remis");
        Optional<Remise> remise = paquet == null ? Optional.empty() : Optional.of(new Remise(paquet,
                instant(ligne, "remise_a"), new Empreinte(ligne.getString("empreinte_remise"))));
        return new DemandeDeTransmission(
                new Consignation(dialecte.lireUuid(ligne, "id"),
                        new IdentifiantEtablissement(ligne.getString("etablissement")),
                        ligne.getString("consignee_par"), instant(ligne, "consignee_a")),
                new TermesDeLaDemande(ligne.getString("objet"), ligne.getObject("recue_le", LocalDate.class),
                        ligne.getObject("echeance", LocalDate.class)),
                remise);
    }

    private static LocalDateTime utc(Instant instant) {
        return LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
    }

    private static Instant instant(ResultSet ligne, String colonne) throws SQLException {
        return ligne.getObject(colonne, LocalDateTime.class).toInstant(ZoneOffset.UTC);
    }
}
