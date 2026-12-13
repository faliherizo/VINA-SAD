package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.facturation.GrilleTarifaire;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/** Une version de la grille tarifaire d'un prestataire (critère 9.1, US-469, Liquibase 152), en ajout seul. */
@Entity
@Immutable
@Table(name = "grille_tarifaire")
public class GrilleTarifaireJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "partenaire_id", nullable = false)
    private UUID partenaire;

    @Column(name = "numero", nullable = false)
    private int numero;

    @Column(name = "empreinte", length = 64, nullable = false)
    private String empreinte;

    @Column(name = "tarifs", nullable = false)
    private int tarifs;

    @Column(name = "motif", length = 300, nullable = false)
    private String motif;

    @Column(name = "par", length = 128, nullable = false)
    private String par;

    @Column(name = "le", nullable = false)
    private Instant le;

    protected GrilleTarifaireJpa() {
    }

    static GrilleTarifaireJpa de(GrilleTarifaire grille) {
        GrilleTarifaireJpa ligne = new GrilleTarifaireJpa();
        ligne.identifiant = grille.identifiant();
        ligne.etablissement = grille.etablissement().code();
        ligne.partenaire = grille.partenaire();
        ligne.numero = grille.numero();
        ligne.empreinte = grille.empreinte();
        ligne.tarifs = grille.tarifs();
        ligne.motif = grille.motif();
        ligne.par = grille.par();
        ligne.le = grille.le();
        return ligne;
    }

    GrilleTarifaire versDomaine() {
        return new GrilleTarifaire(identifiant, new IdentifiantEtablissement(etablissement), partenaire, numero,
                empreinte, tarifs, motif, par, le);
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
