package ca.vinaitsolution.telesoin.infrastructure.persistance;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapKeyColumn;
import jakarta.persistence.Table;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Une valeur de référentiel (ADR-0006) : ses libellés par langue (ADR-0017) et ses attributs
 * sémantiques (ADR-0004) en tables filles, plutôt qu'en colonnes — ajouter une langue ou un attribut
 * ne demande alors aucune migration.
 */
@Entity
@Table(name = "valeur_referentiel")
public class ValeurReferentielJpa {

    @Id
    @Column(name = "id")
    private UUID id;

    @Column(name = "etablissement", length = 32, nullable = false, updatable = false)
    private String etablissement;

    @Column(name = "type_cle", length = 60, nullable = false, updatable = false)
    private String typeCle;

    @Column(name = "code", length = 40, nullable = false, updatable = false)
    private String code;

    @Column(name = "parent_id")
    private UUID parentId;

    @Column(name = "ordre", nullable = false)
    private int ordre;

    @Column(name = "actif", nullable = false)
    private boolean actif;

    @Column(name = "code_externe", length = 60)
    private String codeExterne;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "libelle_referentiel", joinColumns = @JoinColumn(name = "valeur_id"))
    @MapKeyColumn(name = "langue", length = 8)
    @Column(name = "libelle", length = 120, nullable = false)
    private Map<String, String> libelles = new HashMap<>();

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "attribut_referentiel", joinColumns = @JoinColumn(name = "valeur_id"))
    @MapKeyColumn(name = "cle", length = 63)
    @Column(name = "valeur", length = 500, nullable = false)
    private Map<String, String> attributs = new HashMap<>();

    protected ValeurReferentielJpa() {
    }

    ValeurReferentielJpa(UUID id, String etablissement, String typeCle, String code) {
        this.id = id;
        this.etablissement = etablissement;
        this.typeCle = typeCle;
        this.code = code;
    }

    UUID id() { return id; }
    String code() { return code; }
    UUID parentId() { return parentId; }
    int ordre() { return ordre; }
    boolean actif() { return actif; }
    String codeExterne() { return codeExterne; }
    Map<String, String> libelles() { return libelles; }
    Map<String, String> attributs() { return attributs; }

    void actualiser(UUID nouveauParent, int nouvelOrdre, boolean estActif, String externe,
                    Map<String, String> nouveauxLibelles, Map<String, String> nouveauxAttributs) {
        this.parentId = nouveauParent;
        this.ordre = nouvelOrdre;
        this.actif = estActif;
        this.codeExterne = externe;
        this.libelles.clear();
        this.libelles.putAll(nouveauxLibelles);
        this.attributs.clear();
        this.attributs.putAll(nouveauxAttributs);
    }
}
