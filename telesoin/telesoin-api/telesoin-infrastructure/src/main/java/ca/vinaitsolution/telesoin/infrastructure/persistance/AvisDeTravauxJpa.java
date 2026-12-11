package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.travaux.AvisDeTravaux;
import ca.vinaitsolution.telesoin.domain.travaux.IssueDeLAvis;
import ca.vinaitsolution.telesoin.domain.travaux.NatureDeLAvis;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Un avis de travaux envoyé à un établissement (Liquibase 231; ADR-0187), en ajout seul, comme toute preuve. Son rang
 * ordonne les avis d'une même nature pour une fenêtre.
 */
@Entity
@Immutable
@Table(name = "avis_de_travaux")
@IdClass(AvisDeTravauxJpa.Cle.class)
public class AvisDeTravauxJpa extends EntiteAIdentifiantAttribue<AvisDeTravauxJpa.Cle> {

    @Id
    @Column(name = "fenetre")
    private UUID fenetre;

    @Id
    @Enumerated(EnumType.STRING)
    @Column(name = "nature", length = 16)
    private NatureDeLAvis nature;

    @Id
    @Column(name = "rang")
    private int rang;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "courriel", length = 254)
    private String courriel;

    @Enumerated(EnumType.STRING)
    @Column(name = "issue", length = 16, nullable = false)
    private IssueDeLAvis issue;

    @Column(name = "envoye_a", nullable = false)
    private Instant envoyeA;

    protected AvisDeTravauxJpa() {
    }

    /** La ligne de cet avis, au rang donné parmi ceux de sa nature pour sa fenêtre. */
    static AvisDeTravauxJpa de(AvisDeTravaux avis, int rang) {
        AvisDeTravauxJpa ligne = new AvisDeTravauxJpa();
        ligne.fenetre = avis.fenetre();
        ligne.nature = avis.nature();
        ligne.rang = rang;
        ligne.etablissement = avis.etablissement().code();
        ligne.courriel = avis.courriel();
        ligne.issue = avis.envoi().issue();
        ligne.envoyeA = avis.envoi().a();
        return ligne;
    }

    AvisDeTravaux versDomaine() {
        return new AvisDeTravaux(fenetre, new IdentifiantEtablissement(etablissement), courriel, nature,
                new AvisDeTravaux.Envoi(issue, envoyeA));
    }

    @Override
    public Cle getId() {
        return new Cle(fenetre, nature, rang);
    }

    /** Clé composite : la fenêtre, la nature de l'avis et son rang parmi ceux de cette nature. */
    public static class Cle implements Serializable {

        private static final long serialVersionUID = 1L;

        private UUID fenetre;
        private NatureDeLAvis nature;
        private int rang;

        public Cle() {
        }

        public Cle(UUID fenetre, NatureDeLAvis nature, int rang) {
            this.fenetre = fenetre;
            this.nature = nature;
            this.rang = rang;
        }

        @Override
        public boolean equals(Object autre) {
            return autre instanceof Cle cle && Objects.equals(fenetre, cle.fenetre) && nature == cle.nature
                    && rang == cle.rang;
        }

        @Override
        public int hashCode() {
            return Objects.hash(fenetre, nature, rang);
        }
    }
}
