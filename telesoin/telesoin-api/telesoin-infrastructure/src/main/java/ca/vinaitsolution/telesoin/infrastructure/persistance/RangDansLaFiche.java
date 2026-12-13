package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

/**
 * Clé composite d'une ligne rangée dans une fiche d'usager (Liquibase 073) : l'usager et le rang de la ligne.
 * Partagée par les adresses ({@link AdresseDeLaFicheJpa}), les personnes-ressources
 * ({@link PersonneRessourceDeLaFicheJpa}) et les identifiants sources ({@link IdentifiantSourceDeLaFicheJpa}).
 */
public class RangDansLaFiche implements Serializable {

    private static final long serialVersionUID = 1L;

    private UUID usagerId;
    private int rang;

    public RangDansLaFiche() {
    }

    public RangDansLaFiche(UUID usagerId, int rang) {
        this.usagerId = usagerId;
        this.rang = rang;
    }

    @Override
    public boolean equals(Object autre) {
        return autre instanceof RangDansLaFiche cle && Objects.equals(usagerId, cle.usagerId) && rang == cle.rang;
    }

    @Override
    public int hashCode() {
        return Objects.hash(usagerId, rang);
    }
}
