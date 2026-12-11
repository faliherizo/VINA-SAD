package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.donnees.AlgorithmeDeLaCle;
import ca.vinaitsolution.telesoin.domain.donnees.CleDuDestinataire;
import ca.vinaitsolution.telesoin.domain.donnees.CleEnregistree;
import ca.vinaitsolution.telesoin.domain.donnees.DepotClesDuDestinataire;
import ca.vinaitsolution.telesoin.domain.donnees.EmpreinteDeCle;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Registre des clés du destinataire (Liquibase 124, ADR-0083) : ajout seul, la plus récente en vigueur. Une clé
 * remplacée reste au registre : on doit pouvoir dire, des années plus tard, pour quelle clé un paquet a été chiffré.
 */
@Repository
public class DepotClesDuDestinataireJdbc implements DepotClesDuDestinataire {

    private final JdbcClient jdbc;
    private final DialecteSql dialecte;

    public DepotClesDuDestinataireJdbc(JdbcClient jdbc, DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void enregistrer(CleEnregistree enregistree) {
        CleDuDestinataire cle = enregistree.cle();
        jdbc.sql("""
                        insert into cle_du_destinataire
                            (id, etablissement, empreinte, algorithme, bits, armure, enregistree_par, enregistree_a)
                        values (?, ?, ?, ?, ?, ?, ?, ?)
                        """)
                .params(UUID.randomUUID(), enregistree.etablissement().code(), cle.empreinte().valeur(),
                        cle.algorithme().name(), cle.bits(), cle.armure(), enregistree.enregistreePar(),
                        LocalDateTime.ofInstant(enregistree.enregistreeA(), ZoneOffset.UTC))
                .update();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<CleEnregistree> enVigueur(IdentifiantEtablissement etablissement) {
        return jdbc.sql("""
                        select empreinte, algorithme, bits, armure, enregistree_par, enregistree_a
                        from cle_du_destinataire where etablissement = ?
                        order by enregistree_a desc, id
                        """ + dialecte.limiter("1"))
                .param(etablissement.code())
                .query((ligne, rang) -> new CleEnregistree(etablissement,
                        new CleDuDestinataire(new EmpreinteDeCle(ligne.getString("empreinte")),
                                AlgorithmeDeLaCle.valueOf(ligne.getString("algorithme")), ligne.getInt("bits"),
                                ligne.getString("armure")),
                        ligne.getString("enregistree_par"),
                        ligne.getObject("enregistree_a", LocalDateTime.class).toInstant(ZoneOffset.UTC)))
                .optional();
    }
}
