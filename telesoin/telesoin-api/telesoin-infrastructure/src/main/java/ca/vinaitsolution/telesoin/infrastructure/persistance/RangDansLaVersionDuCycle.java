package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

/**
 * Clé composite d'un état ou d'une transition de cycle de vie (Liquibase 048) : la version publiée et le rang dans
 * celle-ci.
 */
public class RangDansLaVersionDuCycle implements Serializable {

    private static final long serialVersionUID = 1L;

    private UUID version;
    private int rang;

    public RangDansLaVersionDuCycle() {
    }

    RangDansLaVersionDuCycle(UUID version, int rang) {
        this.version = version;
        this.rang = rang;
    }

    @Override
    public boolean equals(Object autre) {
        return autre instanceof RangDansLaVersionDuCycle cle && Objects.equals(version, cle.version)
                && rang == cle.rang;
    }

    @Override
    public int hashCode() {
        return Objects.hash(version, rang);
    }
}
