package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.travaux.AnnonceDeTravaux;
import ca.vinaitsolution.telesoin.domain.travaux.EnvironnementDesTravaux;
import ca.vinaitsolution.telesoin.domain.travaux.FenetreDeTravaux;
import ca.vinaitsolution.telesoin.domain.travaux.PlageDeTravaux;
import ca.vinaitsolution.telesoin.domain.travaux.PorteeDesTravaux;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Une fenêtre de travaux planifiés (Liquibase 231; ADR-0187), commune à la plateforme : elle ne porte pas
 * d'établissement, sa portée en nomme ({@link PorteeDeFenetreDeTravauxJpa}). Elle ne change que par son annulation,
 * une mise à jour conditionnelle ({@link FenetresDeTravauxRepository#annuler}).
 */
@Entity
@Table(name = "fenetre_de_travaux")
public class FenetreDeTravauxJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Enumerated(EnumType.STRING)
    @Column(name = "environnement", length = 24, nullable = false, updatable = false)
    private EnvironnementDesTravaux environnement;

    @Column(name = "debut", nullable = false, updatable = false)
    private Instant debut;

    @Column(name = "fin", nullable = false, updatable = false)
    private Instant fin;

    @Column(name = "toute_la_plateforme", nullable = false, updatable = false)
    private boolean touteLaPlateforme;

    @Column(name = "motif", length = 500, nullable = false, updatable = false)
    private String motif;

    @Column(name = "motif_en", length = 500, updatable = false)
    private String motifEn;

    @Column(name = "urgente", nullable = false, updatable = false)
    private boolean urgente;

    @Column(name = "exclue_du_calcul", nullable = false, updatable = false)
    private boolean exclueDuCalcul;

    @Column(name = "annoncee_par", length = 128, nullable = false, updatable = false)
    private String annonceePar;

    @Column(name = "annoncee_a", nullable = false, updatable = false)
    private Instant annonceeA;

    @Column(name = "annulee_par", length = 128, updatable = false)
    private String annuleePar;

    @Column(name = "annulee_a", updatable = false)
    private Instant annuleeA;

    protected FenetreDeTravauxJpa() {
    }

    /** La ligne d'une fenêtre tout juste annoncée. */
    static FenetreDeTravauxJpa annoncee(FenetreDeTravaux fenetre) {
        AnnonceDeTravaux annonce = fenetre.annonce();
        FenetreDeTravauxJpa ligne = new FenetreDeTravauxJpa();
        ligne.identifiant = fenetre.identifiant();
        ligne.environnement = annonce.environnement();
        ligne.debut = annonce.plage().debut();
        ligne.fin = annonce.plage().fin();
        ligne.touteLaPlateforme = annonce.portee().touteLaPlateforme();
        ligne.motif = annonce.motif().enFrancais();
        ligne.motifEn = annonce.motif().enAnglais();
        ligne.urgente = annonce.regime().urgente();
        ligne.exclueDuCalcul = annonce.regime().exclueDuCalcul();
        ligne.annonceePar = fenetre.annoncee().par();
        ligne.annonceeA = fenetre.annoncee().a();
        return ligne;
    }

    /**
     * La fenêtre, avec les établissements de sa portée visibles sous le cloisonnement de la session; aucune si elle
     * ne touche que d'autres établissements que ceux-là : elle ne regarde pas la session.
     */
    Optional<FenetreDeTravaux> versDomaine(Set<IdentifiantEtablissement> visibles) {
        if (!touteLaPlateforme && visibles.isEmpty()) {
            return Optional.empty();
        }
        AnnonceDeTravaux annonce = new AnnonceDeTravaux(environnement, new PlageDeTravaux(debut, fin),
                new PorteeDesTravaux(touteLaPlateforme, visibles), new AnnonceDeTravaux.Motif(motif, motifEn),
                new AnnonceDeTravaux.Regime(urgente, exclueDuCalcul));
        return Optional.of(new FenetreDeTravaux(identifiant, annonce,
                new FenetreDeTravaux.Signature(annonceePar, annonceeA),
                annuleePar == null ? null : new FenetreDeTravaux.Signature(annuleePar, annuleeA)));
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
