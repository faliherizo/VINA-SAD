package ca.vinaitsolution.telesoin.infrastructure.sgbd;

import java.sql.Types;
import org.hibernate.dialect.OracleDialect;
import org.hibernate.engine.jdbc.dialect.spi.DialectResolutionInfo;

/**
 * Le dialecte Hibernate d'Oracle, plus une équivalence que la validation du schéma doit admettre (US-609-i-1,
 * ADR-0260) : un texte sans borne de PostgreSQL ({@code text}) est un {@code clob} sur Oracle, dont le
 * {@code varchar2} se borne à 4000 octets. L'entité, elle, garde son champ {@code String} sans {@code @Lob} — l'y
 * mettre changerait le type de la colonne sur PostgreSQL et SQL Server. Hibernate tient {@code VARCHAR} et
 * {@code CLOB} pour deux types distincts et refuserait de démarrer ({@code ddl-auto: validate}); le pilote d'Oracle,
 * lui, lie et lit un {@code clob} par {@code setString} et {@code getString}.
 *
 * <p>Choisi par le seul profil {@code oracle} ({@code hibernate.dialect}) : PostgreSQL et SQL Server n'en voient rien.
 */
public class DialecteHibernateOracle extends OracleDialect {

    public DialecteHibernateOracle() {
        super();
    }

    public DialecteHibernateOracle(DialectResolutionInfo info) {
        super(info);
    }

    /**
     * Hibernate passe le type attendu par l'entité, puis celui que la base déclare. L'équivalence ajoutée ne va que
     * dans ce sens : une colonne {@code varchar2} n'est pas admise là où l'entité attend un {@code @Lob}.
     */
    @Override
    public boolean equivalentTypes(int typeCode1, int typeCode2) {
        return super.equivalentTypes(typeCode1, typeCode2) || texteEnClob(typeCode1, typeCode2);
    }

    private static boolean texteEnClob(int attendu, int trouve) {
        return (attendu == Types.VARCHAR || attendu == Types.NVARCHAR)
                && (trouve == Types.CLOB || trouve == Types.NCLOB);
    }
}
