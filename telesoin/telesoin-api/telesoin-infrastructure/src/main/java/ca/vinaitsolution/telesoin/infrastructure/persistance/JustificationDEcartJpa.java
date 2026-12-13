package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.route.JustificationDEcart;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/** Le motif d'un écart de route (critère 6.6; ADR-0070, Liquibase 114), en ajout seul. */
@Entity
@Immutable
@Table(name = "justification_d_ecart_de_route")
public class JustificationDEcartJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "occurrence_id", nullable = false)
    private UUID occurrence;

    @Column(name = "motif_valeur_id", nullable = false)
    private UUID motif;

    @Column(name = "precision_motif", length = 600)
    private String precision;

    @Column(name = "justifie_par", length = 128, nullable = false)
    private String par;

    @Column(name = "justifie_a", nullable = false)
    private Instant le;

    protected JustificationDEcartJpa() {
    }

    static JustificationDEcartJpa de(JustificationDEcart justification) {
        JustificationDEcartJpa ligne = new JustificationDEcartJpa();
        ligne.identifiant = justification.identifiant();
        ligne.etablissement = justification.etablissement().code();
        ligne.occurrence = justification.occurrence();
        ligne.motif = justification.motif().valeur();
        ligne.precision = justification.precision();
        ligne.par = justification.par();
        ligne.le = justification.le();
        return ligne;
    }

    JustificationDEcart versDomaine() {
        return new JustificationDEcart(identifiant, new IdentifiantEtablissement(etablissement), occurrence,
                new IdentifiantValeur(motif), precision, par, le);
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
