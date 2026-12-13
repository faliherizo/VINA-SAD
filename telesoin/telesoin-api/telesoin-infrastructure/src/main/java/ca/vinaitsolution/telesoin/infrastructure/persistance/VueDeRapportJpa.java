package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.rapport.AffichageDuRapport;
import ca.vinaitsolution.telesoin.domain.rapport.FiltreDeColonne;
import ca.vinaitsolution.telesoin.domain.rapport.PorteeDuPartage;
import ca.vinaitsolution.telesoin.domain.rapport.SensDuTri;
import ca.vinaitsolution.telesoin.domain.rapport.TriDeColonne;
import ca.vinaitsolution.telesoin.domain.rapport.TypeRapport;
import ca.vinaitsolution.telesoin.domain.rapport.VueEnregistree;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Une vue de rapport enregistrée (critère 11.2 du Devis, Liquibase 081). Ses filtres sont des lignes à part
 * ({@link FiltreDeVueDeRapportJpa}), réécrites à chaque enregistrement. L'auteur et la création ne changent jamais.
 */
@Entity
@Table(name = "vue_de_rapport")
public class VueDeRapportJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false, updatable = false)
    private String etablissement;

    @Column(name = "proprietaire", length = 128, nullable = false, updatable = false)
    private String proprietaire;

    @Column(name = "nom", length = 120, nullable = false)
    private String nom;

    @Column(name = "code_rapport", length = 40, nullable = false)
    private String codeRapport;

    @Column(name = "periode_jours", nullable = false)
    private int periodeJours;

    @Column(name = "code_territoire", length = 64)
    private String codeTerritoire;

    @Column(name = "tri_colonne", length = 64)
    private String triColonne;

    @Column(name = "tri_sens", length = 12)
    private String triSens;

    @Column(name = "partage", length = 16, nullable = false)
    private String partage;

    @Column(name = "equipe_id")
    private UUID equipeId;

    @Column(name = "creee_a", nullable = false, updatable = false)
    private Instant creeeA;

    @Column(name = "modifiee_a", nullable = false)
    private Instant modifieeA;

    protected VueDeRapportJpa() {
    }

    static VueDeRapportJpa de(VueEnregistree vue) {
        VueDeRapportJpa ligne = new VueDeRapportJpa();
        ligne.identifiant = vue.identifiant();
        ligne.etablissement = vue.etablissement().code();
        ligne.proprietaire = vue.proprietaire();
        ligne.creeeA = vue.creeeA();
        ligne.reecrire(vue);
        return ligne;
    }

    /** Ce qui se réécrit à chaque enregistrement : paramètres, tri, partage, dernière modification. */
    void reecrire(VueEnregistree vue) {
        VueEnregistree.Parametres parametres = vue.parametres();
        Optional<TriDeColonne> tri = parametres.affichage().tri();
        this.nom = parametres.nom();
        this.codeRapport = parametres.type().code();
        this.periodeJours = parametres.periodeJours();
        this.codeTerritoire = parametres.codeTerritoire();
        this.triColonne = tri.map(TriDeColonne::colonne).orElse(null);
        this.triSens = tri.map(choisi -> choisi.sens().name()).orElse(null);
        this.partage = vue.partage().portee().name();
        this.equipeId = vue.partage().equipeEventuelle().map(IdentifiantEquipe::valeur).orElse(null);
        this.modifieeA = vue.modifieeA();
    }

    VueEnregistree versDomaine(List<FiltreDeColonne> filtres) {
        TypeRapport type = Arrays.stream(TypeRapport.values()).filter(connu -> connu.code().equals(codeRapport))
                .findFirst().orElseThrow(() -> new IllegalStateException("Rapport inconnu en base : " + codeRapport));
        Optional<TriDeColonne> tri = triColonne == null ? Optional.empty()
                : Optional.of(new TriDeColonne(triColonne, SensDuTri.valueOf(triSens)));
        return new VueEnregistree(identifiant, new IdentifiantEtablissement(etablissement), proprietaire,
                new VueEnregistree.Parametres(nom, type, periodeJours, codeTerritoire,
                        new AffichageDuRapport(filtres, tri)),
                new VueEnregistree.Partage(PorteeDuPartage.valueOf(partage),
                        equipeId == null ? null : new IdentifiantEquipe(equipeId)), creeeA, modifieeA);
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
