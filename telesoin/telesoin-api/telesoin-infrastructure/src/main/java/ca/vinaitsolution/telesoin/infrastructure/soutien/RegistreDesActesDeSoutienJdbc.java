package ca.vinaitsolution.telesoin.infrastructure.soutien;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.soutien.ActeDuSoutien;
import ca.vinaitsolution.telesoin.domain.soutien.PorteeDuSoutien;
import ca.vinaitsolution.telesoin.domain.soutien.RegistreDesActesDeSoutien;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Actes faits sous un accès de soutien (Liquibase 083; ADR-0037), en ajout seul. */
@Repository
public class RegistreDesActesDeSoutienJdbc implements RegistreDesActesDeSoutien {

    private final JdbcClient jdbc;
    private final DialecteSql dialecte;

    public RegistreDesActesDeSoutienJdbc(JdbcClient jdbc, DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void consigner(ActeDuSoutien acte) {
        jdbc.sql("insert into acte_sous_acces_de_soutien (identifiant, acces, etablissement, portee, auteur, survenu_le) "
                        + "values (?, ?, ?, ?, ?, ?)")
                .params(acte.identifiant(), acte.acces(), acte.etablissement().code(), acte.portee().name(),
                        acte.auteur(), DepotAccesDeSoutienJdbc.versBase(acte.survenuLe()))
                .update();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ActeDuSoutien> de(IdentifiantEtablissement etablissement, UUID acces) {
        return jdbc.sql("select identifiant, acces, etablissement, portee, auteur, survenu_le from "
                        + "acte_sous_acces_de_soutien where etablissement = ? and acces = ? "
                        + "order by survenu_le desc, identifiant")
                .params(etablissement.code(), acces)
                .query((ligne, rang) -> new ActeDuSoutien(dialecte.lireUuid(ligne, "identifiant"),
                        dialecte.lireUuid(ligne, "acces"),
                        new IdentifiantEtablissement(ligne.getString("etablissement")),
                        PorteeDuSoutien.valueOf(ligne.getString("portee")), ligne.getString("auteur"),
                        DepotAccesDeSoutienJdbc.depuisBase(ligne, "survenu_le")))
                .list();
    }
}
