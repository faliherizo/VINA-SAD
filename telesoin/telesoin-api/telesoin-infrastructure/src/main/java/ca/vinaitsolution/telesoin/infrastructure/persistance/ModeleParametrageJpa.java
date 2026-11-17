package ca.vinaitsolution.telesoin.infrastructure.persistance;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/** Un modèle de paramétrage, gardé comme document (DYN-06). */
@Entity
@Table(name = "modele_parametrage")
public class ModeleParametrageJpa {

    @Id
    @Column(name = "code", length = 60)
    private String code;

    @Column(name = "libelle", length = 120, nullable = false)
    private String libelle;

    @Column(name = "contenu", nullable = false, columnDefinition = "text")
    private String contenu;

    @Column(name = "capture_par", length = 128, nullable = false)
    private String capturePar;

    @Column(name = "capture_a", nullable = false)
    private Instant captureA;

    protected ModeleParametrageJpa() {
    }

    ModeleParametrageJpa(String code, String libelle, String contenu, String capturePar, Instant captureA) {
        this.code = code;
        this.libelle = libelle;
        this.contenu = contenu;
        this.capturePar = capturePar;
        this.captureA = captureA;
    }

    String contenu() { return contenu; }
}
