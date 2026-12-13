package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.signature.EvenementDeSignatureRecu;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import org.hibernate.annotations.Immutable;

/**
 * Un événement reçu d'un fournisseur de signature (Liquibase 167, ADR-0126), au journal en ajout seul. La clé
 * (fournisseur, identifiant) fait d'une seconde livraison un non-événement. L'établissement n'est connu que si
 * l'enveloppe désigne une signature personnelle.
 */
@Entity
@Immutable
@Table(name = "evenement_de_signature_recu")
@IdClass(EvenementDeSignatureRecuJpa.Cle.class)
public class EvenementDeSignatureRecuJpa extends EntiteAIdentifiantAttribue<EvenementDeSignatureRecuJpa.Cle> {

    @Id
    @Column(name = "fournisseur", length = 40)
    private String fournisseur;

    @Id
    @Column(name = "identifiant", length = 64)
    private String identifiant;

    @Column(name = "type", length = 60, nullable = false)
    private String type;

    @Column(name = "enveloppe", length = 64, nullable = false)
    private String enveloppe;

    @Column(name = "etablissement", length = 32)
    private String etablissement;

    @Column(name = "recu_le", nullable = false)
    private Instant recuLe;

    protected EvenementDeSignatureRecuJpa() {
    }

    static EvenementDeSignatureRecuJpa de(EvenementDeSignatureRecu evenement,
                                          Optional<IdentifiantEtablissement> etablissement) {
        EvenementDeSignatureRecuJpa ligne = new EvenementDeSignatureRecuJpa();
        ligne.fournisseur = evenement.fournisseur();
        ligne.identifiant = evenement.identifiant();
        ligne.type = evenement.type();
        ligne.enveloppe = evenement.enveloppe().identifiant();
        ligne.etablissement = etablissement.map(IdentifiantEtablissement::code).orElse(null);
        ligne.recuLe = evenement.recuLe();
        return ligne;
    }

    @Override
    public Cle getId() {
        return new Cle(fournisseur, identifiant);
    }

    /** Clé composite : le fournisseur et l'identifiant de l'événement chez lui. */
    public static class Cle implements Serializable {

        private static final long serialVersionUID = 1L;

        private String fournisseur;
        private String identifiant;

        public Cle() {
        }

        public Cle(String fournisseur, String identifiant) {
            this.fournisseur = fournisseur;
            this.identifiant = identifiant;
        }

        @Override
        public boolean equals(Object autre) {
            return autre instanceof Cle cle && Objects.equals(fournisseur, cle.fournisseur)
                    && Objects.equals(identifiant, cle.identifiant);
        }

        @Override
        public int hashCode() {
            return Objects.hash(fournisseur, identifiant);
        }
    }
}
