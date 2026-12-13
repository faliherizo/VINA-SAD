package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.demarrage.DepotRapportsDeDemarrage;
import ca.vinaitsolution.telesoin.domain.demarrage.RapportDeDemarrage;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/** Le rapport d'un import de démarrage exécuté et ses comptes (critère 19.13, ADR-0128, Liquibase 170), en ajout seul. */
@Entity
@Immutable
@Table(name = "import_de_demarrage")
public class ImportDeDemarrageJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "auteur", length = 128, nullable = false)
    private String auteur;

    @Column(name = "execute_le", nullable = false)
    private Instant executeLe;

    @Column(name = "nom_fichier", length = 255, nullable = false)
    private String nomFichier;

    @Column(name = "empreinte", length = 64, nullable = false)
    private String empreinte;

    @Column(name = "lues", nullable = false)
    private int lues;

    @Column(name = "nouveaux", nullable = false)
    private int nouveaux;

    @Column(name = "existants", nullable = false)
    private int existants;

    @Column(name = "a_trancher", nullable = false)
    private int aTrancher;

    @Column(name = "refusees", nullable = false)
    private int refusees;

    @Column(name = "suivis_ouverts", nullable = false)
    private int suivisOuverts;

    @Column(name = "suivis_deja", nullable = false)
    private int suivisDeja;

    protected ImportDeDemarrageJpa() {
    }

    static ImportDeDemarrageJpa de(RapportDeDemarrage rapport) {
        RapportDeDemarrage.Comptes comptes = rapport.comptes();
        ImportDeDemarrageJpa ligne = new ImportDeDemarrageJpa();
        ligne.identifiant = rapport.identifiant();
        ligne.etablissement = rapport.etablissement().code();
        ligne.auteur = rapport.auteur();
        ligne.executeLe = rapport.le();
        ligne.nomFichier = rapport.nomFichier();
        ligne.empreinte = rapport.empreinte();
        ligne.lues = comptes.lues();
        ligne.nouveaux = comptes.nouveaux();
        ligne.existants = comptes.existants();
        ligne.aTrancher = comptes.aTrancher();
        ligne.refusees = comptes.refusees();
        ligne.suivisOuverts = comptes.suivisOuverts();
        ligne.suivisDeja = comptes.suivisDejaOuverts();
        return ligne;
    }

    DepotRapportsDeDemarrage.Resume resume() {
        return new DepotRapportsDeDemarrage.Resume(identifiant, auteur, executeLe, nomFichier, empreinte,
                new RapportDeDemarrage.Comptes(lues, nouveaux, existants, aTrancher, refusees, suivisOuverts,
                        suivisDeja));
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
