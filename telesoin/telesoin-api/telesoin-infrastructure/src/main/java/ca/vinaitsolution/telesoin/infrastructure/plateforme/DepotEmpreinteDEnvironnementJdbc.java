package ca.vinaitsolution.telesoin.infrastructure.plateforme;

import ca.vinaitsolution.telesoin.domain.plateforme.DepotEmpreinteDEnvironnement;
import ca.vinaitsolution.telesoin.domain.plateforme.EmpreinteDEnvironnement;
import ca.vinaitsolution.telesoin.domain.plateforme.EmpreinteDisparue;
import ca.vinaitsolution.telesoin.domain.plateforme.NatureDEnvironnement;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Empreinte d'environnement de la base (Liquibase 126; ADR-0086) : une seule ligne, posée par la migration en
 * attente de sa nature, estampillée au premier démarrage. Horodatage en UTC.
 *
 * <p>L'estampillage ne touche qu'une ligne encore en attente : deux instances démarrées ensemble sur une base neuve
 * n'inscrivent qu'une empreinte, celle de la première, et la seconde est jugée sur elle.
 */
@Repository
public class DepotEmpreinteDEnvironnementJdbc implements DepotEmpreinteDEnvironnement {

    private final JdbcClient jdbc;
    private final DialecteSql dialecte;

    public DepotEmpreinteDEnvironnementJdbc(JdbcClient jdbc, DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
    }

    @Override
    public Optional<EmpreinteDEnvironnement> lire() {
        List<Optional<EmpreinteDEnvironnement>> lignes = jdbc
                .sql("select nature, identifiant, estampillee_le, origine from empreinte_d_environnement")
                .query((ligne, rang) -> versDomaine(ligne)).list();
        if (lignes.isEmpty()) {
            throw new EmpreinteDisparue();
        }
        return lignes.get(0);
    }

    @Override
    public EmpreinteDEnvironnement estampiller(EmpreinteDEnvironnement proposee) {
        jdbc.sql("update empreinte_d_environnement set nature = :nature, identifiant = :identifiant, "
                        + "estampillee_le = :le, origine = :origine where nature is null")
                .param("nature", proposee.nature().name())
                .param("identifiant", proposee.identifiant())
                .param("le", LocalDateTime.ofInstant(proposee.estampilleeLe(), ZoneOffset.UTC))
                .param("origine", proposee.origine())
                .update();
        return lire().orElseThrow();
    }

    private Optional<EmpreinteDEnvironnement> versDomaine(ResultSet ligne) throws SQLException {
        String nature = ligne.getString("nature");
        if (nature == null) {
            return Optional.empty();
        }
        return Optional.of(new EmpreinteDEnvironnement(NatureDEnvironnement.valueOf(nature),
                dialecte.lireUuid(ligne, "identifiant"),
                ligne.getObject("estampillee_le", LocalDateTime.class).toInstant(ZoneOffset.UTC),
                ligne.getString("origine")));
    }
}
