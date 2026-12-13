package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.usager.DoublonDUsagers;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Un doublon d'usagers signalé (critère 19.7, ADR-0065, Liquibase 109), en ajout seul : ses décisions s'ajoutent au rang
 * suivant ({@link DecisionSurDoublonJpa}).
 */
@Entity
@Immutable
@Table(name = "doublon_d_usagers")
public class DoublonDUsagersJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "conserve_id", nullable = false)
    private UUID conserve;

    @Column(name = "verse_id", nullable = false)
    private UUID verse;

    @Column(name = "origine", length = 16, nullable = false)
    private String origine;

    @Column(name = "message_id")
    private UUID message;

    @Column(name = "signale_le", nullable = false)
    private Instant signaleLe;

    protected DoublonDUsagersJpa() {
    }

    static DoublonDUsagersJpa de(DoublonDUsagers doublon) {
        DoublonDUsagersJpa ligne = new DoublonDUsagersJpa();
        ligne.identifiant = doublon.identifiant();
        ligne.etablissement = doublon.etablissement().code();
        ligne.conserve = doublon.conserve().valeur();
        ligne.verse = doublon.verse().valeur();
        ligne.origine = doublon.origine().name();
        ligne.message = doublon.message().orElse(null);
        ligne.signaleLe = doublon.signaleLe();
        return ligne;
    }

    /** Le doublon, avec ses décisions dans l'ordre de leur rang. */
    DoublonDUsagers versDomaine(List<DoublonDUsagers.Decision> decisions) {
        return new DoublonDUsagers(identifiant, new IdentifiantEtablissement(etablissement),
                new IdentifiantUsager(conserve), new IdentifiantUsager(verse), DoublonDUsagers.Origine.valueOf(origine),
                Optional.ofNullable(message), signaleLe, decisions);
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
