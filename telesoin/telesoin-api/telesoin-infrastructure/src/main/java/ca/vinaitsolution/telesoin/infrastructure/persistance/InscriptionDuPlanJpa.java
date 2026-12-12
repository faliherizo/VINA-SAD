package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.plan.EntreeDeRegistre;
import com.fasterxml.jackson.core.type.TypeReference;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Une inscription en registre d'une version de plan (critère 4.2, Liquibase 194; ADR-0142), à son rang, en ajout seul.
 * Ses valeurs se rangent en JSON, par code de champ, dans l'ordre des codes.
 */
@Entity
@Immutable
@Table(name = "plan_intervention_inscription")
@IdClass(RangDansLaVersion.class)
public class InscriptionDuPlanJpa extends EntiteAIdentifiantAttribue<RangDansLaVersion> {

    private static final TypeReference<Map<String, String>> VALEURS = new TypeReference<>() {
    };

    @Id
    @Column(name = "version_id")
    private UUID versionId;

    @Id
    @Column(name = "rang")
    private int rang;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "usager_id", nullable = false)
    private UUID usagerId;

    @Column(name = "inscription_cle", nullable = false)
    private UUID inscriptionCle;

    @Column(name = "section", length = 64, nullable = false)
    private String section;

    @Column(name = "numero", nullable = false)
    private int numero;

    @Column(name = "inscrite_le", nullable = false)
    private LocalDate inscriteLe;

    @Column(name = "initiales", length = 8, nullable = false)
    private String initiales;

    @Column(name = "valeurs", nullable = false)
    private String valeurs;

    @Column(name = "close_le")
    private LocalDate closeLe;

    @Column(name = "close_par", length = 8)
    private String closePar;

    protected InscriptionDuPlanJpa() {
    }

    static InscriptionDuPlanJpa de(LigneDeVersion ligne, int rang, EntreeDeRegistre entree) {
        InscriptionDuPlanJpa entite = new InscriptionDuPlanJpa();
        entite.versionId = ligne.version();
        entite.rang = rang;
        entite.etablissement = ligne.etablissement();
        entite.usagerId = ligne.usager();
        entite.inscriptionCle = entree.cle();
        entite.section = entree.section();
        entite.numero = entree.numero();
        entite.inscriteLe = entree.inscription().le();
        entite.initiales = entree.inscription().initiales();
        entite.valeurs = DocumentsJson.ecrire(new TreeMap<>(entree.valeurs()));
        entite.closeLe = entree.cloture().map(EntreeDeRegistre.Visa::le).orElse(null);
        entite.closePar = entree.cloture().map(EntreeDeRegistre.Visa::initiales).orElse(null);
        return entite;
    }

    UUID versionId() {
        return versionId;
    }

    EntreeDeRegistre versDomaine() {
        Optional<EntreeDeRegistre.Visa> cloture = Optional.ofNullable(closeLe)
                .map(le -> new EntreeDeRegistre.Visa(le, closePar));
        return new EntreeDeRegistre(inscriptionCle, section, numero, new EntreeDeRegistre.Visa(inscriteLe, initiales),
                DocumentsJson.lire(valeurs, VALEURS), cloture);
    }

    @Override
    public RangDansLaVersion getId() {
        return new RangDansLaVersion(versionId, rang);
    }
}
