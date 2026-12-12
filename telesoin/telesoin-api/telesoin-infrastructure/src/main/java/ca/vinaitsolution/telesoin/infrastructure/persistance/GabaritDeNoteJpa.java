package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.intervention.GabaritDeNote;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.questionnaire.Applicabilite;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import com.fasterxml.jackson.core.type.TypeReference;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Une version d'un gabarit de note (critère 4.9, Liquibase 100; ADR-0057), en ajout seul : la plus haute de chaque
 * code fait foi. Sa règle d'applicabilité se range en JSON, dimension par dimension.
 */
@Entity
@Immutable
@Table(name = "gabarit_de_note")
public class GabaritDeNoteJpa extends EntiteAIdentifiantAttribue<UUID> {

    private static final TypeReference<ApplicabiliteLue> APPLICABILITE = new TypeReference<>() {
    };

    /** La règle d'applicabilité telle que conservée, dimension par dimension. */
    record ApplicabiliteLue(Set<String> professions, Set<String> roles, Set<String> services,
                            Set<String> programmes, Set<String> territoires, Set<String> contextes) {
    }

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "code", length = 64, nullable = false)
    private String code;

    @Column(name = "version", nullable = false)
    private int version;

    @Column(name = "libelle", length = 120, nullable = false)
    private String libelle;

    @Column(name = "type_valeur_id")
    private UUID typeValeurId;

    @Column(name = "texte", length = 4000, nullable = false)
    private String texte;

    @Column(name = "applicabilite", nullable = false)
    private String applicabilite;

    @Column(name = "actif", nullable = false)
    private boolean actif;

    @Column(name = "defini_par", length = 128, nullable = false)
    private String definiPar;

    @Column(name = "defini_a", nullable = false)
    private Instant definiA;

    protected GabaritDeNoteJpa() {
    }

    static GabaritDeNoteJpa de(GabaritDeNote gabarit) {
        Applicabilite regle = gabarit.applicabilite();
        GabaritDeNoteJpa ligne = new GabaritDeNoteJpa();
        ligne.identifiant = gabarit.identifiant();
        ligne.etablissement = gabarit.etablissement().code();
        ligne.code = gabarit.code();
        ligne.version = gabarit.version();
        ligne.libelle = gabarit.libelle();
        ligne.typeValeurId = gabarit.type() == null ? null : gabarit.type().valeur();
        ligne.texte = gabarit.texte();
        ligne.applicabilite = DocumentsJson.ecrire(new ApplicabiliteLue(regle.professions(), regle.roles(),
                regle.services(), regle.programmes(), regle.territoires(), regle.contextes()));
        ligne.actif = gabarit.actif();
        ligne.definiPar = gabarit.definiPar();
        ligne.definiA = gabarit.definiA();
        return ligne;
    }

    GabaritDeNote versDomaine() {
        ApplicabiliteLue regle = DocumentsJson.lire(applicabilite, APPLICABILITE);
        return new GabaritDeNote(identifiant, new IdentifiantEtablissement(etablissement), code, version, libelle,
                typeValeurId == null ? null : new IdentifiantValeur(typeValeurId), texte,
                new Applicabilite(regle.professions(), regle.roles(), regle.services(), regle.programmes(),
                        regle.territoires(), regle.contextes()), actif, definiPar, definiA);
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
