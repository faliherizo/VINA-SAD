package ca.vinaitsolution.telesoin.infrastructure.signature;

import ca.vinaitsolution.telesoin.domain.signature.Etape;
import ca.vinaitsolution.telesoin.domain.signature.EtapeDuCircuit;
import ca.vinaitsolution.telesoin.domain.signature.GroupeDeSignataires;
import java.sql.ResultSet;
import java.sql.SQLException;

/**
 * La lecture d'une étape de circuit, commune aux étapes des règles et à celles figées sur un document signé
 * (Liquibase 212, ADR-0173) : mêmes colonnes, mêmes valeurs.
 */
final class EtapesDuCircuitJdbc {

    static final String COLONNES = "rang, nature, groupe_nature, groupe, signatures_requises";

    private EtapesDuCircuitJdbc() {
    }

    static EtapeDuCircuit lire(ResultSet ligne, int rang) throws SQLException {
        return new EtapeDuCircuit(ligne.getInt("rang"), Etape.valueOf(ligne.getString("nature")),
                new GroupeDeSignataires(GroupeDeSignataires.Nature.valueOf(ligne.getString("groupe_nature")),
                        ligne.getString("groupe")),
                ligne.getInt("signatures_requises"));
    }
}
