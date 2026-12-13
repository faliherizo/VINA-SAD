package ca.vinaitsolution.telesoin.infrastructure.persistance;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;
import org.hibernate.annotations.DynamicUpdate;

/**
 * Le territoire de résidence d'un usager (critère 1.3, Liquibase 071), facultatif, jamais inventé. Seul le territoire
 * se réécrit, et seulement s'il change : la base historise chaque changement (Liquibase 117, 305), et ne retient pas
 * une réécriture à l'identique.
 */
@Entity
@Table(name = "rattachement_usager")
@DynamicUpdate
public class RattachementDeLUsagerJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "usager_id")
    private UUID usagerId;

    @Column(name = "etablissement", length = 32, nullable = false, updatable = false)
    private String etablissement;

    @Column(name = "code_territoire", length = 64)
    private String territoire;

    protected RattachementDeLUsagerJpa() {
    }

    RattachementDeLUsagerJpa(UUID usagerId, String etablissement, String territoire) {
        this.usagerId = usagerId;
        this.etablissement = etablissement;
        this.territoire = territoire;
    }

    void rattacherA(String nouveau) {
        territoire = nouveau;
    }

    UUID usagerId() {
        return usagerId;
    }

    String territoire() {
        return territoire;
    }

    @Override
    public UUID getId() {
        return usagerId;
    }
}
