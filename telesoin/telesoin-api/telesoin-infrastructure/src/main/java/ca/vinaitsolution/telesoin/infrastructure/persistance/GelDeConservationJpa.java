package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.conservation.ActeDeGel;
import ca.vinaitsolution.telesoin.domain.conservation.GelDeConservation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Un gel de conservation posé (Liquibase 082; ADR-0036), en ajout seul : sa levée est une ligne de plus
 * ({@link LeveeDeGelJpa}), jamais une modification du gel. Un gel vise un usager ou une catégorie, jamais les deux.
 */
@Entity
@Immutable
@Table(name = "gel_de_conservation")
public class GelDeConservationJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "usager")
    private UUID usager;

    @Column(name = "categorie_valeur_id")
    private UUID categorieValeurId;

    @Column(name = "motif", length = 1000, nullable = false)
    private String motif;

    @Column(name = "autorite", length = 300, nullable = false)
    private String autorite;

    @Column(name = "pose_par", length = 128, nullable = false)
    private String posePar;

    @Column(name = "pose_a", nullable = false)
    private Instant poseA;

    protected GelDeConservationJpa() {
    }

    static GelDeConservationJpa de(GelDeConservation gel) {
        ActeDeGel pose = gel.pose();
        GelDeConservationJpa ligne = new GelDeConservationJpa();
        ligne.identifiant = gel.identifiant();
        ligne.etablissement = gel.etablissement().code();
        ligne.usager = gel.usager().orElse(null);
        ligne.categorieValeurId = gel.categorie().map(IdentifiantValeur::valeur).orElse(null);
        ligne.motif = pose.motif();
        ligne.autorite = pose.autorite();
        ligne.posePar = pose.par();
        ligne.poseA = pose.a();
        return ligne;
    }

    GelDeConservation versDomaine(Optional<ActeDeGel> levee) {
        return new GelDeConservation(identifiant, new IdentifiantEtablissement(etablissement), Optional.ofNullable(usager),
                Optional.ofNullable(categorieValeurId).map(IdentifiantValeur::new),
                new ActeDeGel(motif, autorite, posePar, poseA), levee);
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
