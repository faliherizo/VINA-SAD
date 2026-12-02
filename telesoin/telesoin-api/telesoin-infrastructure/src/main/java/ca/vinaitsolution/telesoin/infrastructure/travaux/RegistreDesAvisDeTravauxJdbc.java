package ca.vinaitsolution.telesoin.infrastructure.travaux;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.travaux.AvisDeTravaux;
import ca.vinaitsolution.telesoin.domain.travaux.IssueDeLAvis;
import ca.vinaitsolution.telesoin.domain.travaux.NatureDeLAvis;
import ca.vinaitsolution.telesoin.domain.travaux.RegistreDesAvisDeTravaux;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Registre des avis de travaux (Liquibase 231; ADR-0187), en ajout seul. La table porte l'établissement avisé : la
 * sécurité au niveau des lignes la cloisonne (ADR-0090), l'export l'emporte et la destruction de fin de contrat
 * l'efface sans classement propre.
 */
@Repository
public class RegistreDesAvisDeTravauxJdbc implements RegistreDesAvisDeTravaux {

    private final JdbcClient jdbc;

    public RegistreDesAvisDeTravauxJdbc(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void consigner(List<AvisDeTravaux> avis) {
        for (AvisDeTravaux un : avis) {
            Integer dernier = jdbc.sql("select coalesce(max(rang), 0) from avis_de_travaux where fenetre = ? and nature = ?")
                    .params(un.fenetre(), un.nature().name()).query(Integer.class).single();
            jdbc.sql("insert into avis_de_travaux (fenetre, nature, rang, etablissement, courriel, issue, envoye_a) "
                            + "values (?, ?, ?, ?, ?, ?, ?)")
                    .params(un.fenetre(), un.nature().name(), dernier + 1, un.etablissement().code(), un.courriel(),
                            un.envoi().issue().name(), LocalDateTime.ofInstant(un.envoi().a(), ZoneOffset.UTC))
                    .update();
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<AvisDeTravaux> de(UUID fenetre) {
        return jdbc.sql("select etablissement, courriel, nature, issue, envoye_a from avis_de_travaux "
                        + "where fenetre = ? order by nature, rang")
                .param(fenetre)
                .query((ligne, rang) -> new AvisDeTravaux(fenetre,
                        new IdentifiantEtablissement(ligne.getString("etablissement")), ligne.getString("courriel"),
                        NatureDeLAvis.valueOf(ligne.getString("nature")),
                        new AvisDeTravaux.Envoi(IssueDeLAvis.valueOf(ligne.getString("issue")),
                                ligne.getObject("envoye_a", LocalDateTime.class).toInstant(ZoneOffset.UTC))))
                .list();
    }
}
