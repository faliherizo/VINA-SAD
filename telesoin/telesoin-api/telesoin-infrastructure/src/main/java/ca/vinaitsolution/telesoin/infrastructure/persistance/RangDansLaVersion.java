package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

/**
 * Clé composite d'une ligne rangée dans une version de plan (Liquibase 077 et 194) : la version et le rang de la
 * ligne. Partagée par les éléments ({@link ElementDuPlanJpa}) et les inscriptions ({@link InscriptionDuPlanJpa}).
 */
public class RangDansLaVersion implements Serializable {

    private static final long serialVersionUID = 1L;

    private UUID versionId;
    private int rang;

    public RangDansLaVersion() {
    }

    public RangDansLaVersion(UUID versionId, int rang) {
        this.versionId = versionId;
        this.rang = rang;
    }

    @Override
    public boolean equals(Object autre) {
        return autre instanceof RangDansLaVersion cle && Objects.equals(versionId, cle.versionId) && rang == cle.rang;
    }

    @Override
    public int hashCode() {
        return Objects.hash(versionId, rang);
    }
}
