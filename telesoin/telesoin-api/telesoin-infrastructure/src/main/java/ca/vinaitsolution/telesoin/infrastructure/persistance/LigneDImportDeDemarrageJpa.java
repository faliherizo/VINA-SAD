package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.demarrage.IssueDeLigne;
import ca.vinaitsolution.telesoin.domain.demarrage.IssueDuSuivi;
import ca.vinaitsolution.telesoin.domain.demarrage.RapportDeDemarrage;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Une ligne du rapport d'un import de démarrage, à son numéro (critère 19.13, ADR-0128, Liquibase 170), en ajout seul.
 * Les écarts relevés se rangent en une liste séparée par des virgules, vide s'il n'y en a aucun.
 */
@Entity
@Immutable
@Table(name = "ligne_d_import_de_demarrage")
@IdClass(LigneDImportDeDemarrageJpa.Cle.class)
public class LigneDImportDeDemarrageJpa extends EntiteAIdentifiantAttribue<LigneDImportDeDemarrageJpa.Cle> {

    private static final String SEPARATEUR = ",";

    @Id
    @Column(name = "import_id")
    private UUID importId;

    @Id
    @Column(name = "numero")
    private int numero;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Enumerated(EnumType.STRING)
    @Column(name = "issue", length = 20, nullable = false)
    private IssueDeLigne issue;

    @Enumerated(EnumType.STRING)
    @Column(name = "suivi", length = 20, nullable = false)
    private IssueDuSuivi suivi;

    @Column(name = "usager_id")
    private UUID usagerId;

    @Column(name = "raison", length = 500)
    private String raison;

    @Column(name = "ecarts", length = 200)
    private String ecarts;

    protected LigneDImportDeDemarrageJpa() {
    }

    static LigneDImportDeDemarrageJpa de(RapportDeDemarrage rapport, RapportDeDemarrage.Ligne ligne) {
        LigneDImportDeDemarrageJpa rangee = new LigneDImportDeDemarrageJpa();
        rangee.importId = rapport.identifiant();
        rangee.numero = ligne.numero();
        rangee.etablissement = rapport.etablissement().code();
        rangee.issue = ligne.issue();
        rangee.suivi = ligne.suivi();
        rangee.usagerId = ligne.usager() == null ? null : ligne.usager().valeur();
        rangee.raison = ligne.raison();
        rangee.ecarts = ligne.ecarts().isEmpty() ? null : String.join(SEPARATEUR, ligne.ecarts());
        return rangee;
    }

    RapportDeDemarrage.Ligne versDomaine() {
        return new RapportDeDemarrage.Ligne(numero, issue, suivi, usagerId == null ? null
                : new IdentifiantUsager(usagerId), raison,
                ecarts == null ? List.of() : Arrays.asList(ecarts.split(SEPARATEUR)));
    }

    @Override
    public Cle getId() {
        return new Cle(importId, numero);
    }

    /** Clé composite : l'import et le numéro de la ligne. */
    public static class Cle implements Serializable {

        private static final long serialVersionUID = 1L;

        private UUID importId;
        private int numero;

        public Cle() {
        }

        public Cle(UUID importId, int numero) {
            this.importId = importId;
            this.numero = numero;
        }

        @Override
        public boolean equals(Object autre) {
            return autre instanceof Cle cle && Objects.equals(importId, cle.importId) && numero == cle.numero;
        }

        @Override
        public int hashCode() {
            return Objects.hash(importId, numero);
        }
    }
}
