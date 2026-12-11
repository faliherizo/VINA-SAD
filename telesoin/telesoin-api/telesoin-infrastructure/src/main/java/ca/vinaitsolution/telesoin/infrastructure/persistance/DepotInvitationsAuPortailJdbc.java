package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotInvitationsAuPortail;
import ca.vinaitsolution.telesoin.domain.partenaire.InvitationAuPortail;
import ca.vinaitsolution.telesoin.domain.partenaire.NatureDAvis;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Invitations au portail partenaire et les avis qu'elles signalaient (critère 8.6, ADR-0059, Liquibase 103). */
@Repository
public class DepotInvitationsAuPortailJdbc implements DepotInvitationsAuPortail {

    private final NamedParameterJdbcTemplate jdbc;
    private final DialecteSql dialecte;

    public DepotInvitationsAuPortailJdbc(NamedParameterJdbcTemplate jdbc, DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void consigner(InvitationAuPortail invitation) {
        jdbc.update("insert into invitation_au_portail (identifiant, etablissement, partenaire_id, destinataire, "
                        + "emise_le, remise) values (:invitation, :etablissement, :partenaire, :destinataire, :emiseLe, "
                        + ":remise)",
                new MapSqlParameterSource("invitation", invitation.identifiant())
                        .addValue("etablissement", invitation.etablissement().code())
                        .addValue("partenaire", invitation.partenaire())
                        .addValue("destinataire", invitation.destinataire())
                        .addValue("emiseLe", LocalDateTime.ofInstant(invitation.emiseLe(), ZoneOffset.UTC))
                        .addValue("remise", invitation.remise()));
        for (InvitationAuPortail.CleDAvis avis : invitation.avis()) {
            jdbc.update("insert into invitation_au_portail_avis (invitation_id, etablissement, nature, reference, le) "
                            + "values (:invitation, :etablissement, :nature, :reference, :le)",
                    new MapSqlParameterSource("invitation", invitation.identifiant())
                            .addValue("etablissement", invitation.etablissement().code())
                            .addValue("nature", avis.nature().name())
                            .addValue("reference", avis.reference())
                            .addValue("le", LocalDateTime.ofInstant(avis.le(), ZoneOffset.UTC)));
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Set<InvitationAuPortail.CleDAvis> signales(IdentifiantEtablissement etablissement, UUID partenaire) {
        return new HashSet<>(jdbc.query("select a.nature, a.reference, a.le from invitation_au_portail_avis a "
                        + "join invitation_au_portail i on i.identifiant = a.invitation_id "
                        + "where i.etablissement = :etablissement and i.partenaire_id = :partenaire and i.remise",
                new MapSqlParameterSource("etablissement", etablissement.code()).addValue("partenaire", partenaire),
                (ligne, rang) -> new InvitationAuPortail.CleDAvis(NatureDAvis.valueOf(ligne.getString("nature")),
                        dialecte.lireUuid(ligne, "reference"),
                        ligne.getObject("le", LocalDateTime.class).toInstant(ZoneOffset.UTC))));
    }
}
