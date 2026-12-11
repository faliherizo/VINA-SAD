package ca.vinaitsolution.telesoin.infrastructure.journal;

import ca.vinaitsolution.telesoin.domain.identite.RegistreDesTentativesSurCompteInconnu;
import ca.vinaitsolution.telesoin.domain.identite.TentativeSurCompteInconnu;
import ca.vinaitsolution.telesoin.domain.partage.FenetreTemporelle;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * Registre d'exploitation des tentatives sur un compte inconnu (devis 18.13, US-474, Liquibase 155).
 *
 * <p>Aucun établissement n'est imputé : un identifiant qu'aucun compte ne porte n'appartient à personne. L'identifiant
 * saisi n'est jamais conservé : seule son empreinte HMAC-SHA256, sous une clé propre à la base tirée au premier usage,
 * l'est — elle rapproche les tentatives répétées sur un même identifiant sans permettre de le retrouver par une simple
 * liste de noms candidats.
 *
 * <p>Il se lit par période, page par page, les plus récentes d'abord (US-508, ADR-0130, Liquibase 174) : chaque
 * tentative avec le nombre de celles de la période qui portent la même empreinte, compté par la base.
 */
@Component
public class RegistreDesTentativesInconnues implements RegistreDesTentativesSurCompteInconnu {

    private final JdbcClient jdbc;
    private final SecureRandom alea;
    private final DialecteSql dialecte;

    @Autowired
    public RegistreDesTentativesInconnues(JdbcClient jdbc, DialecteSql dialecte) {
        this(jdbc, new SecureRandom(), dialecte);
    }

    RegistreDesTentativesInconnues(JdbcClient jdbc, SecureRandom alea, DialecteSql dialecte) {
        this.jdbc = jdbc;
        this.dialecte = dialecte;
        this.alea = alea;
    }

    /** Consigne la tentative; rend l'empreinte, seule trace de l'identifiant saisi. */
    public String consigner(String identifiantSaisi, String voie, Instant survenue) {
        String empreinte = empreinte(identifiantSaisi == null ? "" : identifiantSaisi.trim().toLowerCase(Locale.ROOT));
        jdbc.sql("insert into tentative_sur_compte_inconnu (identifiant, survenue_a, empreinte, voie) values (?, ?, ?, ?)")
                .params(UUID.randomUUID(), java.sql.Timestamp.from(survenue), empreinte, voie).update();
        return empreinte;
    }

    @Override
    public Page<TentativeSurCompteInconnu> pendant(FenetreTemporelle periode, Pagination pagination) {
        Timestamp debut = Timestamp.from(periode.debut());
        // PostgreSQL garde la microseconde : la dernière nanoseconde du jour, arrondie, tomberait au jour suivant.
        Timestamp fin = Timestamp.from(periode.fin().truncatedTo(ChronoUnit.MICROS));
        long total = jdbc.sql("select count(*) from tentative_sur_compte_inconnu where survenue_a between ? and ?")
                .params(debut, fin).query(Long.class).single();
        List<TentativeSurCompteInconnu> tentatives = jdbc.sql("select identifiant, survenue_a, empreinte, voie, "
                        + "count(*) over (partition by empreinte) as repetitions from tentative_sur_compte_inconnu "
                        + "where survenue_a between :debut and :fin order by survenue_a desc, identifiant "
                        + dialecte.paginer(":taille", ":decalage"))
                .param("debut", debut).param("fin", fin).param("taille", pagination.taillePage())
                .param("decalage", pagination.decalage())
                .query((ligne, rang) -> new TentativeSurCompteInconnu(dialecte.lireUuid(ligne, "identifiant"),
                        ligne.getTimestamp("survenue_a").toInstant(), ligne.getString("empreinte"),
                        ligne.getString("voie"), ligne.getLong("repetitions")))
                .list();
        return Page.de(tentatives, pagination, total);
    }

    private String empreinte(String identifiant) {
        byte[] cle = HexFormat.of().parseHex(cle());
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(cle, "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(identifiant.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException absente) {
            throw new IllegalStateException("HMAC-SHA256 absent de la JVM.", absente);
        }
    }

    /* Tirée une fois pour la base; deux instances qui la tirent ensemble gardent la première inscrite. */
    private String cle() {
        return jdbc.sql("select cle from cle_des_tentatives where rang = 1").query(String.class).optional()
                .orElseGet(() -> {
                    byte[] tiree = new byte[32];
                    alea.nextBytes(tiree);
                    try {
                        jdbc.sql("insert into cle_des_tentatives (rang, cle) values (1, ?)")
                                .param(HexFormat.of().formatHex(tiree)).update();
                    } catch (DuplicateKeyException devancee) {
                        // Une autre instance l'a tirée entre la lecture et l'écriture : la sienne fait foi.
                    }
                    return jdbc.sql("select cle from cle_des_tentatives where rang = 1").query(String.class).single();
                });
    }
}
