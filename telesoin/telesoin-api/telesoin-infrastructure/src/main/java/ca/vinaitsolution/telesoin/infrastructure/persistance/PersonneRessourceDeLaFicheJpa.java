package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.usager.FicheUsager;
import ca.vinaitsolution.telesoin.domain.usager.PersonneRessource;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.util.Optional;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Une personne-ressource de la fiche d'un usager, à son rang (critère 3.2, Liquibase 073), remplacée en entier avec
 * les autres à chaque révision.
 */
@Entity
@Immutable
@Table(name = "fiche_usager_personne_ressource")
@IdClass(RangDansLaFiche.class)
public class PersonneRessourceDeLaFicheJpa extends EntiteAIdentifiantAttribue<RangDansLaFiche> {

    @Id
    @Column(name = "usager_id")
    private UUID usagerId;

    @Id
    @Column(name = "rang")
    private int rang;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "nom", length = 120, nullable = false)
    private String nom;

    @Column(name = "lien_valeur_id", nullable = false)
    private UUID lien;

    @Column(name = "role_valeur_id", nullable = false)
    private UUID role;

    @Column(name = "telephone", length = 40)
    private String telephone;

    @Column(name = "courriel", length = 254)
    private String courriel;

    protected PersonneRessourceDeLaFicheJpa() {
    }

    static PersonneRessourceDeLaFicheJpa de(FicheUsager fiche, int rang, PersonneRessource personne) {
        PersonneRessourceDeLaFicheJpa ligne = new PersonneRessourceDeLaFicheJpa();
        ligne.usagerId = fiche.usager().valeur();
        ligne.etablissement = fiche.etablissement().code();
        ligne.rang = rang;
        ligne.nom = personne.nom();
        ligne.lien = personne.lien().valeur();
        ligne.role = personne.role().valeur();
        ligne.telephone = personne.telephone().orElse(null);
        ligne.courriel = personne.courriel().orElse(null);
        return ligne;
    }

    PersonneRessource versDomaine() {
        return new PersonneRessource(nom, new IdentifiantValeur(lien), new IdentifiantValeur(role),
                Optional.ofNullable(telephone), Optional.ofNullable(courriel));
    }

    UUID usager() {
        return usagerId;
    }

    @Override
    public RangDansLaFiche getId() {
        return new RangDansLaFiche(usagerId, rang);
    }
}
