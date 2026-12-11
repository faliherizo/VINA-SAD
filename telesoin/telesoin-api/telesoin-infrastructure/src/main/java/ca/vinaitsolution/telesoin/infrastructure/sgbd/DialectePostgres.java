package ca.vinaitsolution.telesoin.infrastructure.sgbd;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * PostgreSQL : type {@code uuid} natif, que le pilote lie et lit tel quel; bornes en {@code limit … offset …}, le
 * texte que les adaptateurs écrivaient avant le portage (US-609-d), à l'octet près. Upserts en {@code insert … on
 * conflict} (US-609-e) : l'index unique départage la ligne insérée et sa concurrente, sans verrou à poser.
 */
public final class DialectePostgres implements DialecteSql {

    @Override
    public Sgbd sgbd() {
        return Sgbd.POSTGRESQL;
    }

    @Override
    public Object versBase(UUID valeur) {
        return valeur;
    }

    @Override
    public UUID lireUuid(ResultSet ligne, String colonne) throws SQLException {
        return ligne.getObject(colonne, UUID.class);
    }

    @Override
    public String limiter(String nombre) {
        return "limit " + BorneDeRequete.exiger(nombre);
    }

    @Override
    public String paginer(String nombre, String decalage) {
        return "limit " + BorneDeRequete.exigerNommeeOuEntiere(nombre) + " offset "
                + BorneDeRequete.exigerNommeeOuEntiere(decalage);
    }

    /**
     * {@code insert into … on conflict …}, la cible du conflit telle que l'adaptateur la nommait avant le portage :
     * colonnes, contrainte, ou aucune (n'importe quelle clé unique). Sans alias : H2, base du profil par défaut, refuse
     * {@code insert into … as …}; la ligne présente se désigne dans un incrément par le nom de la table, la valeur
     * proposée se lit dans {@code excluded}.
     */
    @Override
    public String upsert(Upsert upsert) {
        StringBuilder sql = new StringBuilder("insert into ").append(upsert.table()).append(" (")
                .append(String.join(", ", upsert.colonnes())).append(") values (")
                .append(String.join(", ", upsert.valeurs())).append(") on conflict").append(cible(upsert));
        if (upsert.affectations().isEmpty()) {
            sql.append(" do nothing");
        } else {
            sql.append(" do update set ").append(upsert.affectations().stream()
                    .map(affectation -> affectation.colonne() + " = " + (affectation.incrementee()
                            ? nomCourt(upsert.table()) + "." + affectation.colonne() + " + 1"
                            : "excluded." + affectation.colonne()))
                    .collect(Collectors.joining(", ")));
        }
        upsert.renvoyee().ifPresent(colonne -> sql.append(" returning ").append(colonne));
        return sql.toString();
    }

    private static String nomCourt(String table) {
        return table.substring(table.lastIndexOf('.') + 1);
    }

    private static String cible(Upsert upsert) {
        return switch (upsert.cible()) {
            case COLONNES -> " (" + String.join(", ", upsert.cles().getFirst()) + ")";
            case CONTRAINTE -> " on constraint " + upsert.contrainte();
            case AUCUNE -> "";
        };
    }
}
