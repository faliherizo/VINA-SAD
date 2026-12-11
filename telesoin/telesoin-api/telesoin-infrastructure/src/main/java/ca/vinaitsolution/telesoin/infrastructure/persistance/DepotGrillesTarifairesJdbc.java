package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.facturation.DepotGrillesTarifaires;
import ca.vinaitsolution.telesoin.domain.facturation.DepotTarifs;
import ca.vinaitsolution.telesoin.domain.facturation.GrilleTarifaire;
import ca.vinaitsolution.telesoin.domain.facturation.Tarif;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Versions des grilles tarifaires et leurs tarifs (critère 9.1, US-469, Liquibase 152), en ajout seul. */
@Repository
public class DepotGrillesTarifairesJdbc implements DepotGrillesTarifaires {

    private final NamedParameterJdbcTemplate jdbc;
    private final DepotTarifs tarifs;
    private final DialecteSql dialecte;

    public DepotGrillesTarifairesJdbc(NamedParameterJdbcTemplate jdbc, DepotTarifs tarifs, DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
        this.tarifs = tarifs;
    }

    @Override
    @Transactional
    public void mettreEnVigueur(GrilleTarifaire grille, List<Tarif> lesTarifs) {
        jdbc.update("insert into grille_tarifaire (identifiant, etablissement, partenaire_id, numero, empreinte, tarifs, "
                        + "motif, par, le) values (:grille, :etablissement, :partenaire, :numero, :empreinte, :tarifs, "
                        + ":motif, :par, :le)",
                new MapSqlParameterSource("grille", grille.identifiant())
                        .addValue("etablissement", grille.etablissement().code())
                        .addValue("partenaire", grille.partenaire()).addValue("numero", grille.numero())
                        .addValue("empreinte", grille.empreinte()).addValue("tarifs", grille.tarifs())
                        .addValue("motif", grille.motif()).addValue("par", grille.par())
                        .addValue("le", LocalDateTime.ofInstant(grille.le(), ZoneOffset.UTC)));
        for (Tarif tarif : lesTarifs) {
            tarifs.ajouter(tarif);
            jdbc.update("insert into tarif_de_grille (grille_id, tarif_id, etablissement) values (:grille, :tarif, "
                    + ":etablissement)", new MapSqlParameterSource("grille", grille.identifiant())
                    .addValue("tarif", tarif.identifiant()).addValue("etablissement", grille.etablissement().code()));
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<GrilleTarifaire> duPartenaire(ContexteAutorisation contexte, UUID partenaire) {
        return jdbc.query("select * from grille_tarifaire where etablissement = :etablissement and partenaire_id = "
                        + ":partenaire order by numero desc", new MapSqlParameterSource("etablissement",
                        contexte.etablissement().code()).addValue("partenaire", partenaire),
                (ligne, rang) -> new GrilleTarifaire(dialecte.lireUuid(ligne, "identifiant"),
                        new IdentifiantEtablissement(ligne.getString("etablissement")),
                        dialecte.lireUuid(ligne, "partenaire_id"), ligne.getInt("numero"),
                        ligne.getString("empreinte"), ligne.getInt("tarifs"), ligne.getString("motif"),
                        ligne.getString("par"), ligne.getObject("le", LocalDateTime.class).toInstant(ZoneOffset.UTC)));
    }
}
