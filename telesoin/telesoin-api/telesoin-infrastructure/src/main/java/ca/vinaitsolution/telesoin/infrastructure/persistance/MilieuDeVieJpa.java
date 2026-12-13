package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.usager.MilieuDeVie;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/** Un milieu de vie déclaré (addenda 1, Q15; Liquibase 210; ADR-0172), en ajout seul. */
@Entity
@Immutable
@Table(name = "milieu_de_vie")
public class MilieuDeVieJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "usager_id", nullable = false)
    private UUID usagerId;

    @Column(name = "type_valeur_id", nullable = false)
    private UUID type;

    @Column(name = "ressource_id")
    private UUID ressource;

    @Column(name = "precision_milieu", length = 200)
    private String precision;

    @Column(name = "adresse", length = 300, nullable = false)
    private String adresse;

    @Column(name = "depuis", nullable = false)
    private LocalDate depuis;

    @Column(name = "declare_par", length = 128, nullable = false)
    private String declarePar;

    @Column(name = "declare_le", nullable = false)
    private Instant declareLe;

    protected MilieuDeVieJpa() {
    }

    static MilieuDeVieJpa de(MilieuDeVie milieu) {
        MilieuDeVie.Lieu lieu = milieu.lieu();
        MilieuDeVieJpa ligne = new MilieuDeVieJpa();
        ligne.identifiant = milieu.identifiant();
        ligne.etablissement = milieu.etablissement().code();
        ligne.usagerId = milieu.usager().valeur();
        ligne.type = lieu.type().valeur();
        ligne.ressource = lieu.ressource().orElse(null);
        ligne.precision = lieu.precision().orElse(null);
        ligne.adresse = lieu.adresse();
        ligne.depuis = milieu.depuis();
        ligne.declarePar = milieu.declaration().par();
        ligne.declareLe = milieu.declaration().le();
        return ligne;
    }

    MilieuDeVie versDomaine() {
        return new MilieuDeVie(identifiant, new IdentifiantUsager(usagerId), new IdentifiantEtablissement(etablissement),
                new MilieuDeVie.Lieu(new IdentifiantValeur(type), Optional.ofNullable(ressource),
                        Optional.ofNullable(precision), adresse),
                depuis, new MilieuDeVie.Declaration(declarePar, declareLe));
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
