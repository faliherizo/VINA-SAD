package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.communication.echanges.AppelDeFil;
import ca.vinaitsolution.telesoin.domain.communication.echanges.EtatDeLAppelDeFil;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Un appel lancé depuis un fil d'échanges (ADR-0182, Liquibase 224) : son lancement ne change plus; son état et ses
 * instants se rangent à chaque geste ({@link AppelsDeFilRepository#ranger}). Rien n'y est enregistré de la voix ni de
 * l'image.
 */
@Entity
@Table(name = "appel_de_fil")
public class AppelDeFilJpa {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false, updatable = false)
    private String etablissement;

    @Column(name = "fil_id", nullable = false, updatable = false)
    private UUID fil;

    @Column(name = "lance_par", length = 128, nullable = false, updatable = false)
    private String lancePar;

    @Column(name = "lance_le", nullable = false, updatable = false)
    private Instant lanceLe;

    @Column(name = "avec_video", nullable = false, updatable = false)
    private boolean avecVideo;

    @Column(name = "etat", length = 16, nullable = false)
    private String etat;

    @Column(name = "debute_le")
    private Instant debuteLe;

    @Column(name = "termine_le")
    private Instant termineLe;

    protected AppelDeFilJpa() {
    }

    UUID identifiant() {
        return identifiant;
    }

    /** L'appel, avec ses invités. */
    AppelDeFil versDomaine(List<AppelDeFil.Invite> invites) {
        return AppelDeFil.reconstituer(new AppelDeFil.Lancement(identifiant, fil,
                new IdentifiantEtablissement(etablissement), lancePar, lanceLe, avecVideo),
                new AppelDeFil.Deroulement(EtatDeLAppelDeFil.valueOf(etat), Optional.ofNullable(debuteLe),
                        Optional.ofNullable(termineLe), invites));
    }
}
