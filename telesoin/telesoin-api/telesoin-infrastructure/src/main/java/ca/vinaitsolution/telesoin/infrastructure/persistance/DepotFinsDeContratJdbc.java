package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.donnees.AccuseDeReception;
import ca.vinaitsolution.telesoin.domain.donnees.DepotFinsDeContrat;
import ca.vinaitsolution.telesoin.domain.donnees.EngagementDeFinDeContrat;
import ca.vinaitsolution.telesoin.domain.donnees.FinDeContrat;
import ca.vinaitsolution.telesoin.domain.donnees.RemiseDeFinDeContrat;
import ca.vinaitsolution.telesoin.domain.journal.Empreinte;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.Upsert;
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
 * Suivi des fins de contrat (FONC-S05), en ajout seul : chaque fait s'insère s'il manque, et une
 * ligne déjà présente n'est jamais réécrite ({@code on conflict do nothing}). Horodatages en UTC.
 */
@Repository
public class DepotFinsDeContratJdbc implements DepotFinsDeContrat {

    private static final Upsert ENGAGER = Upsert.dans("fin_de_contrat").colonne("etablissement", "?")
            .colonne("engagee_a", "?").colonne("engagee_par", "?").colonne("expiration", "?").colonne("echeance", "?")
            .surChaqueCle(List.of("etablissement")).neRienFaire();
    private static final Upsert REMETTRE = Upsert.dans("remise_de_fin_de_contrat").colonne("etablissement", "?")
            .colonne("paquet", "?").colonne("empreinte", "?").colonne("remise_a", "?").colonne("remise_par", "?")
            .colonne("moyen", "?").surChaqueCle(List.of("etablissement")).neRienFaire();
    private static final Upsert ACCUSER = Upsert.dans("accuse_de_fin_de_contrat").colonne("etablissement", "?")
            .colonne("accuse_a", "?").colonne("signataire", "?").colonne("fonction", "?")
            .surChaqueCle(List.of("etablissement")).neRienFaire();

    private final JdbcClient jdbc;
    private final DialecteSql dialecte;

    public DepotFinsDeContratJdbc(JdbcClient jdbc, DialecteSql dialecte) {
        this.jdbc = jdbc;
        this.dialecte = dialecte;
    }

    @Override
    @Transactional
    public void enregistrer(FinDeContrat fin) {
        String code = fin.etablissement().code();
        EngagementDeFinDeContrat engagement = fin.engagement();
        jdbc.sql(dialecte.upsert(ENGAGER))
                .params(code, utc(engagement.engageeA()), engagement.engageePar(), engagement.expiration(),
                        engagement.echeance())
                .update();
        fin.remise().ifPresent(remise -> jdbc.sql(dialecte.upsert(REMETTRE))
                .params(code, remise.paquet(), remise.empreinte().valeur(), utc(remise.remiseA()),
                        remise.remisePar(), remise.moyen())
                .update());
        fin.accuse().ifPresent(accuse -> jdbc.sql(dialecte.upsert(ACCUSER))
                .params(code, utc(accuse.accuseA()), accuse.signataire(), accuse.fonction())
                .update());
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<FinDeContrat> de(IdentifiantEtablissement etablissement) {
        return jdbc.sql("""
                        select f.engagee_a, f.engagee_par, f.expiration, f.echeance,
                               r.paquet, r.empreinte, r.remise_a, r.remise_par, r.moyen,
                               a.accuse_a, a.signataire, a.fonction
                        from fin_de_contrat f
                        left join remise_de_fin_de_contrat r on r.etablissement = f.etablissement
                        left join accuse_de_fin_de_contrat a on a.etablissement = f.etablissement
                        where f.etablissement = ?
                        """)
                .param(etablissement.code())
                .query((ligne, rang) -> new FinDeContrat(etablissement,
                        new EngagementDeFinDeContrat(instant(ligne.getObject("engagee_a", LocalDateTime.class)),
                                ligne.getString("engagee_par"), ligne.getObject("expiration", LocalDate.class),
                                ligne.getObject("echeance", LocalDate.class)),
                        remise(ligne), accuse(ligne)))
                .optional();
    }

    private Optional<RemiseDeFinDeContrat> remise(ResultSet ligne) throws SQLException {
        UUID paquet = dialecte.lireUuid(ligne, "paquet");
        if (paquet == null) {
            return Optional.empty();
        }
        return Optional.of(new RemiseDeFinDeContrat(paquet, new Empreinte(ligne.getString("empreinte")),
                instant(ligne.getObject("remise_a", LocalDateTime.class)), ligne.getString("remise_par"),
                ligne.getString("moyen")));
    }

    private static Optional<AccuseDeReception> accuse(ResultSet ligne) throws SQLException {
        LocalDateTime accuseA = ligne.getObject("accuse_a", LocalDateTime.class);
        if (accuseA == null) {
            return Optional.empty();
        }
        return Optional.of(new AccuseDeReception(instant(accuseA), ligne.getString("signataire"),
                ligne.getString("fonction")));
    }

    private static LocalDateTime utc(Instant instant) {
        return LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
    }

    private static Instant instant(LocalDateTime utc) {
        return utc.toInstant(ZoneOffset.UTC);
    }
}
