package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.usager.AdresseDeLUsager;
import ca.vinaitsolution.telesoin.domain.usager.FicheUsager;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.util.Optional;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Une adresse de la fiche d'un usager, à son rang (critère 3.2, Liquibase 073). Une révision remplace les adresses en
 * entier : une ligne ne se réécrit pas, elle s'efface et se réinsère.
 */
@Entity
@Immutable
@Table(name = "fiche_usager_adresse")
@IdClass(RangDansLaFiche.class)
public class AdresseDeLaFicheJpa extends EntiteAIdentifiantAttribue<RangDansLaFiche> {

    @Id
    @Column(name = "usager_id")
    private UUID usagerId;

    @Id
    @Column(name = "rang")
    private int rang;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "type_valeur_id", nullable = false)
    private UUID type;

    @Column(name = "adresse_civique", length = 200, nullable = false)
    private String adresseCivique;

    @Column(name = "complement", length = 100)
    private String complement;

    @Column(name = "municipalite", length = 120, nullable = false)
    private String municipalite;

    @Column(name = "province", length = 60)
    private String province;

    @Column(name = "code_postal", length = 7)
    private String codePostal;

    @Column(name = "lieu_de_prestation", nullable = false)
    private boolean lieuDePrestation;

    @Column(name = "indications", length = 500)
    private String indications;

    protected AdresseDeLaFicheJpa() {
    }

    static AdresseDeLaFicheJpa de(FicheUsager fiche, int rang, AdresseDeLUsager adresse) {
        AdresseDeLaFicheJpa ligne = new AdresseDeLaFicheJpa();
        ligne.usagerId = fiche.usager().valeur();
        ligne.etablissement = fiche.etablissement().code();
        ligne.rang = rang;
        ligne.type = adresse.type().valeur();
        ligne.adresseCivique = adresse.adresseCivique();
        ligne.complement = adresse.complement().orElse(null);
        ligne.municipalite = adresse.municipalite();
        ligne.province = adresse.province().orElse(null);
        ligne.codePostal = adresse.codePostal().orElse(null);
        ligne.lieuDePrestation = adresse.lieuDePrestation();
        ligne.indications = adresse.indications().orElse(null);
        return ligne;
    }

    AdresseDeLUsager versDomaine() {
        return new AdresseDeLUsager(new IdentifiantValeur(type), adresseCivique, Optional.ofNullable(complement),
                municipalite, Optional.ofNullable(province), Optional.ofNullable(codePostal), lieuDePrestation,
                Optional.ofNullable(indications));
    }

    UUID usager() {
        return usagerId;
    }

    @Override
    public RangDansLaFiche getId() {
        return new RangDansLaFiche(usagerId, rang);
    }
}
