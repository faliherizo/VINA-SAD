package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.conservation.ActionALEcheance;
import ca.vinaitsolution.telesoin.domain.conservation.ElementDEpuration;
import ca.vinaitsolution.telesoin.domain.conservation.ObjetConserve;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/** Un élément d'une proposition d'épuration, à son rang (Liquibase 082, 131 et 132; ADR-0091, ADR-0092), en ajout seul. */
@Entity
@Immutable
@Table(name = "element_d_epuration")
@IdClass(RangDansLaProposition.class)
public class ElementDEpurationJpa extends EntiteAIdentifiantAttribue<RangDansLaProposition> {

    @Id
    @Column(name = "proposition")
    private UUID proposition;

    @Id
    @Column(name = "rang")
    private int rang;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Enumerated(EnumType.STRING)
    @Column(name = "objet", length = 32, nullable = false)
    private ObjetConserve objet;

    @Column(name = "usager")
    private UUID usager;

    @Column(name = "echeance", nullable = false)
    private LocalDate echeance;

    @Column(name = "volume", nullable = false)
    private long volume;

    @Column(name = "fondement", length = 2000, nullable = false)
    private String fondement;

    @Column(name = "categorie_de_piece")
    private UUID categorieDePiece;

    @Enumerated(EnumType.STRING)
    @Column(name = "a_l_echeance", length = 16, nullable = false)
    private ActionALEcheance aLEcheance;

    protected ElementDEpurationJpa() {
    }

    /** L'élément à ce rang (à partir de 1) de la proposition. */
    static ElementDEpurationJpa de(UUID proposition, int rang, String etablissement, ElementDEpuration element) {
        ElementDEpurationJpa ligne = new ElementDEpurationJpa();
        ligne.proposition = proposition;
        ligne.rang = rang;
        ligne.etablissement = etablissement;
        ligne.objet = element.objet();
        ligne.usager = element.usager().orElse(null);
        ligne.echeance = element.echeance();
        ligne.volume = element.volume();
        ligne.fondement = element.fondement();
        ligne.categorieDePiece = element.categorieDePiece().map(IdentifiantValeur::valeur).orElse(null);
        ligne.aLEcheance = element.aLEcheance();
        return ligne;
    }

    UUID proposition() {
        return proposition;
    }

    ElementDEpuration versDomaine() {
        return new ElementDEpuration(objet, Optional.ofNullable(usager), echeance, volume, fondement,
                Optional.ofNullable(categorieDePiece).map(IdentifiantValeur::new), aLEcheance);
    }

    @Override
    public RangDansLaProposition getId() {
        return new RangDansLaProposition(proposition, rang);
    }
}
