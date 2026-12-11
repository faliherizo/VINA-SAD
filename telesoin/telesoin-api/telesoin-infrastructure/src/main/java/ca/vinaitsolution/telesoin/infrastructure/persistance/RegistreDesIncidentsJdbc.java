package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.incident.EmpreinteDAlerte;
import ca.vinaitsolution.telesoin.domain.incident.EtatDuSignal;
import ca.vinaitsolution.telesoin.domain.incident.GraviteDIncident;
import ca.vinaitsolution.telesoin.domain.incident.IncidentDExploitation;
import ca.vinaitsolution.telesoin.domain.incident.JournalDesSignauxDAlerte;
import ca.vinaitsolution.telesoin.domain.incident.SignalDAlerte;
import ca.vinaitsolution.telesoin.domain.incident.SourceDIncidents;
import ca.vinaitsolution.telesoin.domain.partage.FenetreTemporelle;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.Upsert;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Registre des incidents d'exploitation (Liquibase 140, ADR-0100) : les signaux d'Alertmanager en ajout seul, relus
 * en incidents. Une notification répétée bute sur l'unicité (empreinte, début, état) et n'est pas consignée.
 *
 * <p>La lecture d'une période prend les signaux de chaque occurrence commencée avant sa fin, puis laisse au domaine
 * le regroupement et le filtre « a eu cours pendant la période » : la règle est écrite une fois.
 */
@Repository
public class RegistreDesIncidentsJdbc implements JournalDesSignauxDAlerte, SourceDIncidents {

    /* La clé primaire est tirée au hasard : seule l'unicité (empreinte, début, état) écarte une répétition. */
    private static final Upsert CONSIGNER = Upsert.dans("signal_d_alerte").colonne("id", "?").colonne("empreinte", "?")
            .colonne("alerte", "?").colonne("gravite", "?").colonne("etat", "?").colonne("resume", "?")
            .colonne("debut_a", "?").colonne("retabli_a", "?").colonne("recu_a", "?")
            .surChaqueCle(List.of("id"), List.of("empreinte", "debut_a", "etat")).neRienFaire();

    private final JdbcClient jdbc;
    private final DialecteSql dialecte;

    public RegistreDesIncidentsJdbc(JdbcClient jdbc, DialecteSql dialecte) {
        this.jdbc = jdbc;
        this.dialecte = dialecte;
    }

    @Override
    @Transactional
    public boolean consigner(SignalDAlerte signal) {
        return jdbc.sql(dialecte.upsert(CONSIGNER))
                .params(dialecte.versBase(UUID.randomUUID()), signal.empreinte().valeur(), signal.alerte(),
                        signal.gravite().name(), signal.etat().name(),signal.resume(), utc(signal.debutA()),
                        signal.retabliA().map(RegistreDesIncidentsJdbc::utc).orElse(null), utc(signal.recuA()))
                .update() == 1;
    }

    @Override
    @Transactional(readOnly = true)
    public List<IncidentDExploitation> survenusPendant(FenetreTemporelle periode) {
        List<SignalDAlerte> signaux = jdbc.sql("""
                        select empreinte, alerte, gravite, etat, resume, debut_a, retabli_a, recu_a
                        from signal_d_alerte where debut_a <= ?
                        """)
                .param(utc(periode.fin()))
                .query((ligne, rang) -> signal(ligne))
                .list();
        return IncidentDExploitation.regrouper(signaux).stream()
                .filter(incident -> incident.aEuCoursPendant(periode)).toList();
    }

    private static SignalDAlerte signal(ResultSet ligne) throws SQLException {
        return new SignalDAlerte(new EmpreinteDAlerte(ligne.getString("empreinte")), ligne.getString("alerte"),
                GraviteDIncident.valueOf(ligne.getString("gravite")), EtatDuSignal.valueOf(ligne.getString("etat")),
                ligne.getString("resume"), instant(ligne, "debut_a"),
                Optional.ofNullable(ligne.getObject("retabli_a", LocalDateTime.class))
                        .map(retabli -> retabli.toInstant(ZoneOffset.UTC)),
                instant(ligne, "recu_a"));
    }

    private static Instant instant(ResultSet ligne, String colonne) throws SQLException {
        return ligne.getObject(colonne, LocalDateTime.class).toInstant(ZoneOffset.UTC);
    }

    private static LocalDateTime utc(Instant instant) {
        return LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
    }
}
