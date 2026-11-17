package ca.vinaitsolution.telesoin.infrastructure.persistance;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/** Registre des établissements — la seule table qui ne porte pas de colonne « etablissement ». */
@Entity
@Table(name = "etablissement")
public class EtablissementJpa {

    @Id
    @Column(name = "code", nullable = false, updatable = false, length = 32)
    private String code;

    @Column(name = "nom", nullable = false, length = 180)
    private String nom;

    @Column(name = "etat", length = 20, nullable = false)
    private String etat;

    @Column(name = "inscrit_a", nullable = false, updatable = false)
    private Instant inscritA;

    @Column(name = "inscrit_par", nullable = false, updatable = false, length = 64)
    private String inscritPar;

    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }

    public String getNom() { return nom; }
    public void setNom(String nom) { this.nom = nom; }

    public String getEtat() { return etat; }
    public void setEtat(String etat) { this.etat = etat; }

    public Instant getInscritA() { return inscritA; }
    public void setInscritA(Instant inscritA) { this.inscritA = inscritA; }

    public String getInscritPar() { return inscritPar; }
    public void setInscritPar(String inscritPar) { this.inscritPar = inscritPar; }
}
