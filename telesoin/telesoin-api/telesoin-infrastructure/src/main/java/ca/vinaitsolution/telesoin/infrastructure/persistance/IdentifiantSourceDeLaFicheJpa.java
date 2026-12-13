package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.usager.FicheUsager;
import ca.vinaitsolution.telesoin.domain.usager.IdentifiantSource;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Un identifiant source de la fiche d'un usager, à son rang (critère 3.2, Liquibase 073). La base refuse qu'un même
 * identifiant d'un même système désigne deux usagers de l'établissement.
 */
@Entity
@Immutable
@Table(name = "fiche_usager_identifiant_source")
@IdClass(RangDansLaFiche.class)
public class IdentifiantSourceDeLaFicheJpa extends EntiteAIdentifiantAttribue<RangDansLaFiche> {

    @Id
    @Column(name = "usager_id")
    private UUID usagerId;

    @Id
    @Column(name = "rang")
    private int rang;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "systeme_valeur_id", nullable = false)
    private UUID systeme;

    @Column(name = "valeur", length = 64, nullable = false)
    private String valeur;

    protected IdentifiantSourceDeLaFicheJpa() {
    }

    static IdentifiantSourceDeLaFicheJpa de(FicheUsager fiche, int rang, IdentifiantSource identifiant) {
        IdentifiantSourceDeLaFicheJpa ligne = new IdentifiantSourceDeLaFicheJpa();
        ligne.usagerId = fiche.usager().valeur();
        ligne.etablissement = fiche.etablissement().code();
        ligne.rang = rang;
        ligne.systeme = identifiant.systeme().valeur();
        ligne.valeur = identifiant.valeur();
        return ligne;
    }

    IdentifiantSource versDomaine() {
        return new IdentifiantSource(new IdentifiantValeur(systeme), valeur);
    }

    UUID usager() {
        return usagerId;
    }

    @Override
    public RangDansLaFiche getId() {
        return new RangDansLaFiche(usagerId, rang);
    }
}
