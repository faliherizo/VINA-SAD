package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.usager.ModificationDeLaFiche;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Une version de la fiche d'un usager, à son numéro (critère 3.4, Liquibase 073), en ajout seul. L'unicité (usager,
 * numéro) refuse deux modifications concurrentes qui prétendraient au même numéro.
 */
@Entity
@Immutable
@Table(name = "fiche_usager_version")
public class VersionDeLaFicheJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "usager_id", nullable = false)
    private UUID usagerId;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "numero", nullable = false)
    private int numero;

    @Column(name = "auteur", length = 128, nullable = false)
    private String auteur;

    @Column(name = "survenue_a", nullable = false)
    private Instant survenueA;

    protected VersionDeLaFicheJpa() {
    }

    static VersionDeLaFicheJpa de(UUID identifiant, int numero, ModificationDeLaFiche modification) {
        VersionDeLaFicheJpa ligne = new VersionDeLaFicheJpa();
        ligne.identifiant = identifiant;
        ligne.usagerId = modification.usager().valeur();
        ligne.etablissement = modification.etablissement().code();
        ligne.numero = numero;
        ligne.auteur = modification.auteur();
        ligne.survenueA = modification.survenueA();
        return ligne;
    }

    int numero() {
        return numero;
    }

    String auteur() {
        return auteur;
    }

    Instant survenueA() {
        return survenueA;
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
