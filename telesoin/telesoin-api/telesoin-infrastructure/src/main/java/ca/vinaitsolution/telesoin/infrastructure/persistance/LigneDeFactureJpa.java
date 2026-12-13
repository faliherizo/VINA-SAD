package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.facturation.EcartDeFacture;
import ca.vinaitsolution.telesoin.domain.facturation.LigneDeFacture;
import ca.vinaitsolution.telesoin.domain.facturation.RapprochementDeFacture;
import ca.vinaitsolution.telesoin.domain.facturation.UniteDeTarif;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.hibernate.annotations.Immutable;

/**
 * Une ligne d'une facture de prestataire, à son rang, et ce que le rapprochement en a dit (critère 9.1; ADR-0067,
 * Liquibase 111), en ajout seul. Les montants sont des cents entiers; la quantité est un décimal à deux décimales
 * ({@code numeric(10, 2)} / {@code decimal(10, 2)}) : la base l'arrondit à l'écriture et la rend à cette échelle sur
 * les deux SGBD. Les écarts se rangent triés, séparés par des virgules.
 */
@Entity
@Immutable
@Table(name = "ligne_de_facture")
@IdClass(LigneDeFactureJpa.Cle.class)
public class LigneDeFactureJpa extends EntiteAIdentifiantAttribue<LigneDeFactureJpa.Cle> {

    @Id
    @Column(name = "facture_id")
    private UUID facture;

    @Id
    @Column(name = "rang")
    private int rang;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "nam", length = 12, nullable = false)
    private String nam;

    @Column(name = "jour", nullable = false)
    private LocalDate jour;

    @Column(name = "service", length = 60, nullable = false)
    private String service;

    @Column(name = "quantite", precision = 10, scale = 2, nullable = false)
    private BigDecimal quantite;

    @Column(name = "montant_en_cents", nullable = false)
    private long montantEnCents;

    @Column(name = "montant_attendu")
    private Long montantAttendu;

    @Column(name = "ecarts", length = 300, nullable = false)
    private String ecarts;

    @Enumerated(EnumType.STRING)
    @Column(name = "unite", length = 8)
    private UniteDeTarif unite;

    protected LigneDeFactureJpa() {
    }

    static LigneDeFactureJpa de(UUID facture, String etablissement, RapprochementDeFacture.LigneRapprochee rapprochee) {
        LigneDeFacture ligne = rapprochee.ligne();
        LigneDeFactureJpa enBase = new LigneDeFactureJpa();
        enBase.facture = facture;
        enBase.rang = ligne.rang();
        enBase.etablissement = etablissement;
        enBase.nam = ligne.nam();
        enBase.jour = ligne.jour();
        enBase.service = ligne.codeDeService();
        enBase.quantite = ligne.quantite();
        enBase.montantEnCents = ligne.montantEnCents();
        enBase.montantAttendu = rapprochee.montantAttendu().orElse(null);
        enBase.ecarts = rapprochee.ecarts().stream().sorted().map(Enum::name).collect(Collectors.joining(","));
        enBase.unite = ligne.unite().orElse(null);
        return enBase;
    }

    RapprochementDeFacture.LigneRapprochee versDomaine() {
        return new RapprochementDeFacture.LigneRapprochee(new LigneDeFacture(rang, nam, jour, service, quantite,
                montantEnCents, Optional.ofNullable(unite)), ecarts.isEmpty() ? Set.of()
                : Arrays.stream(ecarts.split(",")).map(EcartDeFacture::valueOf).collect(Collectors.toSet()),
                Optional.ofNullable(montantAttendu));
    }

    /** Les écarts tels que le rapprochement les a notés, en clair, pour la lecture des services facturés (7.4). */
    List<String> ecartsEnClair() {
        return ecarts.isBlank() ? List.of() : Arrays.stream(ecarts.split(",")).map(String::strip)
                .map(code -> EcartDeFacture.valueOf(code).enClair()).toList();
    }

    UUID facture() {
        return facture;
    }

    int rang() {
        return rang;
    }

    LocalDate jour() {
        return jour;
    }

    String service() {
        return service;
    }

    @Override
    public Cle getId() {
        return new Cle(facture, rang);
    }

    /** Clé composite : la facture et le rang de la ligne. */
    public static class Cle implements Serializable {

        private static final long serialVersionUID = 1L;

        private UUID facture;
        private int rang;

        public Cle() {
        }

        public Cle(UUID facture, int rang) {
            this.facture = facture;
            this.rang = rang;
        }

        @Override
        public boolean equals(Object autre) {
            return autre instanceof Cle cle && Objects.equals(facture, cle.facture) && rang == cle.rang;
        }

        @Override
        public int hashCode() {
            return Objects.hash(facture, rang);
        }
    }
}
