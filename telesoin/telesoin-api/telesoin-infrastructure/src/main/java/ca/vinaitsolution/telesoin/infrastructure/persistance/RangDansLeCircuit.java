package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

/**
 * Clé composite d'une étape de circuit de signature (Liquibase 212, ADR-0173) : ce qui porte le circuit — une version
 * de règle ou un document signé — et le rang de l'étape. Partagée par {@link EtapeDeRegleDeSignatureJpa} et
 * {@link EtapeDeDocumentSigneJpa}.
 */
public class RangDansLeCircuit implements Serializable {

    private static final long serialVersionUID = 1L;

    private UUID porteur;
    private int rang;

    public RangDansLeCircuit() {
    }

    public RangDansLeCircuit(UUID porteur, int rang) {
        this.porteur = porteur;
        this.rang = rang;
    }

    @Override
    public boolean equals(Object autre) {
        return autre instanceof RangDansLeCircuit cle && Objects.equals(porteur, cle.porteur) && rang == cle.rang;
    }

    @Override
    public int hashCode() {
        return Objects.hash(porteur, rang);
    }
}
