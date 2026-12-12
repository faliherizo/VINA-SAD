package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.questionnaire.RetraitDeVersion;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Le retrait d'une version de gabarit de note (critère 4.10, US-615, Liquibase 258; ADR-0219), en ajout seul. La
 * base n'admet qu'un retrait par version.
 */
@Entity
@Immutable
@Table(name = "gabarit_de_note_retrait")
public class RetraitDeGabaritDeNoteJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "code", length = 64, nullable = false)
    private String code;

    @Column(name = "version", nullable = false)
    private int version;

    @Column(name = "effectif_a", nullable = false)
    private Instant effectifA;

    @Column(name = "consigne_a", nullable = false)
    private Instant consigneA;

    @Column(name = "auteur", length = 128, nullable = false)
    private String auteur;

    @Column(name = "motif", length = 500, nullable = false)
    private String motif;

    protected RetraitDeGabaritDeNoteJpa() {
    }

    static RetraitDeGabaritDeNoteJpa de(UUID identifiant, RetraitDeVersion retrait) {
        RetraitDeGabaritDeNoteJpa ligne = new RetraitDeGabaritDeNoteJpa();
        ligne.identifiant = identifiant;
        ligne.etablissement = retrait.etablissement().code();
        ligne.code = retrait.code();
        ligne.version = retrait.numeroVersion();
        ligne.effectifA = retrait.effectifA();
        ligne.consigneA = retrait.consigneA();
        ligne.auteur = retrait.auteur();
        ligne.motif = retrait.motif();
        return ligne;
    }

    RetraitDeVersion versDomaine() {
        return new RetraitDeVersion(code, version, new IdentifiantEtablissement(etablissement), effectifA, consigneA,
                auteur, motif);
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
