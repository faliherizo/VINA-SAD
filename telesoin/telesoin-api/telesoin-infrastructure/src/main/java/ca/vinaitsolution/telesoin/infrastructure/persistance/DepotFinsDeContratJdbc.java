package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.donnees.AccuseDeReception;
import ca.vinaitsolution.telesoin.domain.donnees.DepotFinsDeContrat;
import ca.vinaitsolution.telesoin.domain.donnees.EngagementDeFinDeContrat;
import ca.vinaitsolution.telesoin.domain.donnees.FinDeContrat;
import ca.vinaitsolution.telesoin.domain.donnees.RemiseDeFinDeContrat;
import ca.vinaitsolution.telesoin.domain.journal.Empreinte;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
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

    private final JdbcClient jdbc;

    public DepotFinsDeContratJdbc(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void enregistrer(FinDeContrat fin) {
        String code = fin.etablissement().code();
        EngagementDeFinDeContrat engagement = fin.engagement();
        jdbc.sql("""
                        insert into fin_de_contrat (etablissement, engagee_a, engagee_par, expiration, echeance)
                        values (?, ?, ?, ?, ?) on conflict do nothing
                        """)
                .params(code, utc(engagement.engageeA()), engagement.engageePar(), engagement.expiration(),
                        engagement.echeance())
                .update();
        fin.remise().ifPresent(remise -> jdbc.sql("""
                        insert into remise_de_fin_de_contrat (etablissement, paquet, empreinte, remise_a, remise_par, moyen)
                        values (?, ?, ?, ?, ?, ?) on conflict do nothing
                        """)
                .params(code, remise.paquet(), remise.empreinte().valeur(), utc(remise.remiseA()),
                        remise.remisePar(), remise.moyen())
                .update());
        fin.accuse().ifPresent(accuse -> jdbc.sql("""
                        insert into accuse_de_fin_de_contrat (etablissement, accuse_a, signataire, fonction)
                        values (?, ?, ?, ?) on conflict do nothing
                        """)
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

    private static Optional<RemiseDeFinDeContrat> remise(ResultSet ligne) throws SQLException {
        UUID paquet = ligne.getObject("paquet", UUID.class);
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
