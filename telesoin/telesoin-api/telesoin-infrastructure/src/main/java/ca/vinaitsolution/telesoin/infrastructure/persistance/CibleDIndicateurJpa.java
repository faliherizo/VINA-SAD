package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.rapport.CibleDIndicateur;
import ca.vinaitsolution.telesoin.domain.rapport.IndicateurCible;
import ca.vinaitsolution.telesoin.domain.rapport.NiveauDeRegroupement;
import ca.vinaitsolution.telesoin.domain.rapport.PorteeDeCible;
import ca.vinaitsolution.telesoin.domain.rapport.StatistiqueCiblee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Une version de cible d'indicateur (addenda 1, Q33; Liquibase 216; ADR-0175), en ajout seul : la base refuse toute
 * réécriture hors destruction de fin de contrat.
 */
@Entity
@Immutable
@Table(name = "cible_indicateur")
public class CibleDIndicateurJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Enumerated(EnumType.STRING)
    @Column(name = "indicateur", length = 32, nullable = false)
    private IndicateurCible indicateur;

    @Enumerated(EnumType.STRING)
    @Column(name = "statistique", length = 16, nullable = false)
    private StatistiqueCiblee statistique;

    @Enumerated(EnumType.STRING)
    @Column(name = "niveau", length = 16, nullable = false)
    private NiveauDeRegroupement niveau;

    @Column(name = "valeur_referentiel_id")
    private UUID regroupement;

    @Column(name = "valeur", precision = 6, scale = 1)
    private BigDecimal valeur;

    @Column(name = "valide_du", nullable = false)
    private LocalDate du;

    @Column(name = "valide_au")
    private LocalDate au;

    @Column(name = "source", length = 200)
    private String source;

    @Column(name = "declaree_par", length = 128, nullable = false)
    private String declareePar;

    @Column(name = "declaree_le", nullable = false)
    private Instant declareeLe;

    protected CibleDIndicateurJpa() {
    }

    /** La ligne d'une version déclarée. */
    static CibleDIndicateurJpa de(CibleDIndicateur cible) {
        CibleDIndicateurJpa ligne = new CibleDIndicateurJpa();
        ligne.identifiant = cible.identifiant();
        ligne.etablissement = cible.etablissement().code();
        ligne.indicateur = cible.indicateur();
        ligne.statistique = cible.statistique();
        ligne.niveau = cible.portee().niveau();
        ligne.regroupement = cible.portee().valeurEventuelle().map(IdentifiantValeur::valeur).orElse(null);
        ligne.valeur = cible.valeur();
        ligne.du = cible.validite().du();
        ligne.au = cible.validite().au();
        ligne.source = cible.source();
        ligne.declareePar = cible.declaration().par();
        ligne.declareeLe = cible.declaration().le();
        return ligne;
    }

    /** La version que cette ligne range. */
    CibleDIndicateur versDomaine() {
        return new CibleDIndicateur(identifiant, new IdentifiantEtablissement(etablissement), indicateur, statistique,
                new PorteeDeCible(niveau, Optional.ofNullable(regroupement).map(IdentifiantValeur::new).orElse(null)),
                valeur, new CibleDIndicateur.Validite(du, au), source,
                new CibleDIndicateur.Declaration(declareePar, declareeLe));
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
