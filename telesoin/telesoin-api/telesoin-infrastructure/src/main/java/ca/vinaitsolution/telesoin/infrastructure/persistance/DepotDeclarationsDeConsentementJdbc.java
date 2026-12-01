package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.consentement.DeclarationDeConsentement;
import ca.vinaitsolution.telesoin.domain.consentement.DepotDeclarationsDeConsentement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Historique des consentements par finalité (Liquibase 075; ADR-0028), en ajout seul : ce dépôt
 * n'écrit que des insertions, et la base refuse toute modification ou suppression hors d'une
 * destruction sur instruction.
 */
@Repository
public class DepotDeclarationsDeConsentementJdbc implements DepotDeclarationsDeConsentement {

    private final JdbcClient jdbc;

    public DepotDeclarationsDeConsentementJdbc(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void ajouter(DeclarationDeConsentement declaration) {
        DeclarationDeConsentement.Preuve preuve = declaration.preuve();
        try {
            jdbc.sql("insert into consentement_finalite (identifiant, etablissement, usager_id, finalite_valeur_id, rang, "
                            + "nature, survenue_a, recueilli_par, moyen_valeur_id, version_du_texte, motif) "
                            + "values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)")
                    .params(declaration.identifiant(), declaration.etablissement().code(), declaration.usager().valeur(),
                            declaration.finalite().valeur(), declaration.rang(), declaration.nature().name(),
                            LocalDateTime.ofInstant(preuve.survenueA(), ZoneOffset.UTC), preuve.recueilliPar(),
                            preuve.moyen().valeur(), preuve.versionDuTexte(), preuve.motif())
                    .update();
        } catch (DuplicateKeyException concurrente) {
            throw new RegleMetierViolee("refus.infrastructure.persistance.autre-declaration-vient-etre-consignee-finalite-relisez",
                    "Une autre déclaration vient d'être consignée pour cette finalité : "
                    + "relisez l'historique avant de recommencer.");
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<DeclarationDeConsentement> deLUsager(IdentifiantEtablissement etablissement, IdentifiantUsager usager) {
        return jdbc.sql("select identifiant, etablissement, usager_id, finalite_valeur_id, rang, nature, survenue_a, "
                        + "recueilli_par, moyen_valeur_id, version_du_texte, motif from consentement_finalite "
                        + "where etablissement = ? and usager_id = ? order by finalite_valeur_id, rang")
                .params(etablissement.code(), usager.valeur())
                .query(DepotDeclarationsDeConsentementJdbc::versDomaine).list();
    }

    private static DeclarationDeConsentement versDomaine(ResultSet ligne, int rang) throws SQLException {
        return new DeclarationDeConsentement(ligne.getObject("identifiant", UUID.class),
                new IdentifiantEtablissement(ligne.getString("etablissement")),
                new IdentifiantUsager(ligne.getObject("usager_id", UUID.class)),
                new IdentifiantValeur(ligne.getObject("finalite_valeur_id", UUID.class)),
                ligne.getInt("rang"),
                DeclarationDeConsentement.Nature.valueOf(ligne.getString("nature")),
                new DeclarationDeConsentement.Preuve(
                        ligne.getObject("survenue_a", LocalDateTime.class).toInstant(ZoneOffset.UTC),
                        ligne.getString("recueilli_par"),
                        new IdentifiantValeur(ligne.getObject("moyen_valeur_id", UUID.class)),
                        ligne.getString("version_du_texte"),
                        ligne.getString("motif")));
    }
}
