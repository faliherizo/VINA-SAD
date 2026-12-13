package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.communication.echanges.Participation;
import ca.vinaitsolution.telesoin.domain.communication.echanges.RoleDansLeFil;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * La participation d'un compte à un fil d'échanges (ADR-0182, Liquibase 224), en ajout seul : sa fin s'inscrit à part
 * ({@link FinDeParticipationAUnFilJpa}).
 */
@Entity
@Immutable
@Table(name = "participation_a_un_fil")
public class ParticipationAUnFilJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "fil_id", nullable = false)
    private UUID fil;

    @Column(name = "compte", length = 128, nullable = false)
    private String compte;

    @Column(name = "role", length = 16, nullable = false)
    private String role;

    @Column(name = "partenaire_id")
    private UUID partenaire;

    @Column(name = "depuis", nullable = false)
    private Instant depuis;

    protected ParticipationAUnFilJpa() {
    }

    static ParticipationAUnFilJpa de(UUID fil, IdentifiantEtablissement etablissement, Participation participation) {
        ParticipationAUnFilJpa ligne = new ParticipationAUnFilJpa();
        ligne.identifiant = participation.identifiant();
        ligne.etablissement = etablissement.code();
        ligne.fil = fil;
        ligne.compte = participation.compte();
        ligne.role = participation.role().name();
        ligne.partenaire = participation.partenaire().orElse(null);
        ligne.depuis = participation.depuis();
        return ligne;
    }

    UUID fil() {
        return fil;
    }

    /** La participation, close à cet instant s'il est donné. */
    Participation versDomaine(Instant jusqua) {
        return new Participation(identifiant, compte, RoleDansLeFil.valueOf(role), Optional.ofNullable(partenaire),
                depuis, Optional.ofNullable(jusqua));
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
