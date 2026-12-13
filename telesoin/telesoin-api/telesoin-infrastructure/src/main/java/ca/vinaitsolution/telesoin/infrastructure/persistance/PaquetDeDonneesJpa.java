package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.donnees.ChiffrementDuPaquet;
import ca.vinaitsolution.telesoin.domain.donnees.ContenuDuPaquet;
import ca.vinaitsolution.telesoin.domain.donnees.EmpreinteDeCle;
import ca.vinaitsolution.telesoin.domain.donnees.EnTeteDuPaquet;
import ca.vinaitsolution.telesoin.domain.donnees.FichierDuPaquet;
import ca.vinaitsolution.telesoin.domain.donnees.PaquetDeDonnees;
import ca.vinaitsolution.telesoin.domain.journal.Empreinte;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * La preuve d'un paquet de données produit (FONC-T07, Liquibase 045 et 124; ADR-0083), en ajout seul : une preuve qu'on
 * pourrait réécrire ne prouverait rien. Un paquet chiffré garde aussi la clé de son destinataire et l'empreinte du
 * fichier chiffré remis; la base refuse un chiffrement décrit à moitié ({@code ck_paquet_chiffre_complet}).
 */
@Entity
@Immutable
@Table(name = "paquet_de_donnees")
public class PaquetDeDonneesJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "id")
    private UUID id;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "produit_a", nullable = false)
    private Instant produitA;

    @Column(name = "produit_par", length = 128, nullable = false)
    private String produitPar;

    @Column(name = "version_du_schema", length = 255, nullable = false)
    private String versionDuSchema;

    @Column(name = "empreinte", length = 64, nullable = false)
    private String empreinte;

    @Column(name = "octets", nullable = false)
    private long octets;

    @Column(name = "demande")
    private UUID demande;

    @Column(name = "cle_du_destinataire", length = 64)
    private String cleDuDestinataire;

    @Column(name = "empreinte_chiffree", length = 64)
    private String empreinteChiffree;

    @Column(name = "octets_chiffres")
    private Long octetsChiffres;

    protected PaquetDeDonneesJpa() {
    }

    static PaquetDeDonneesJpa de(PaquetDeDonnees paquet) {
        EnTeteDuPaquet entete = paquet.entete();
        ContenuDuPaquet contenu = paquet.contenu();
        Optional<ChiffrementDuPaquet> chiffrement = paquet.chiffrement();
        PaquetDeDonneesJpa ligne = new PaquetDeDonneesJpa();
        ligne.id = entete.identifiant();
        ligne.etablissement = entete.etablissement().code();
        ligne.produitA = entete.produitA();
        ligne.produitPar = entete.produitPar();
        ligne.versionDuSchema = contenu.versionDuSchema();
        ligne.empreinte = contenu.empreinte().valeur();
        ligne.octets = contenu.octets();
        ligne.demande = paquet.demande().orElse(null);
        ligne.cleDuDestinataire = chiffrement.map(chiffre -> chiffre.destinataire().valeur()).orElse(null);
        ligne.empreinteChiffree = chiffrement.map(chiffre -> chiffre.empreinte().valeur()).orElse(null);
        ligne.octetsChiffres = chiffrement.map(ChiffrementDuPaquet::octets).orElse(null);
        return ligne;
    }

    PaquetDeDonnees versDomaine(List<FichierDuPaquet> fichiers) {
        Optional<ChiffrementDuPaquet> chiffrement = cleDuDestinataire == null ? Optional.empty()
                : Optional.of(new ChiffrementDuPaquet(new EmpreinteDeCle(cleDuDestinataire),
                        new Empreinte(empreinteChiffree), octetsChiffres));
        return new PaquetDeDonnees(
                new EnTeteDuPaquet(id, new IdentifiantEtablissement(etablissement), produitA, produitPar),
                new ContenuDuPaquet(versionDuSchema, fichiers, new Empreinte(empreinte), octets),
                Optional.ofNullable(demande), chiffrement);
    }

    @Override
    public UUID getId() {
        return id;
    }
}
