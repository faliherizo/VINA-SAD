package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.donnees.AlgorithmeDeLaCle;
import ca.vinaitsolution.telesoin.domain.donnees.CleDuDestinataire;
import ca.vinaitsolution.telesoin.domain.donnees.CleEnregistree;
import ca.vinaitsolution.telesoin.domain.donnees.EmpreinteDeCle;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Une clé publique du destinataire des exports, au registre (Liquibase 124, ADR-0083), en ajout seul : une clé
 * remplacée y reste. L'armure est une clé publique; aucune clé privée n'est jamais conservée.
 */
@Entity
@Immutable
@Table(name = "cle_du_destinataire")
public class CleDuDestinataireJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "id")
    private UUID id;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "empreinte", length = 64, nullable = false)
    private String empreinte;

    @Enumerated(EnumType.STRING)
    @Column(name = "algorithme", length = 16, nullable = false)
    private AlgorithmeDeLaCle algorithme;

    @Column(name = "bits", nullable = false)
    private int bits;

    @Column(name = "armure", nullable = false, columnDefinition = "text")
    private String armure;

    @Column(name = "enregistree_par", length = 128, nullable = false)
    private String enregistreePar;

    @Column(name = "enregistree_a", nullable = false)
    private Instant enregistreeA;

    protected CleDuDestinataireJpa() {
    }

    static CleDuDestinataireJpa de(UUID id, CleEnregistree enregistree) {
        CleDuDestinataire cle = enregistree.cle();
        CleDuDestinataireJpa ligne = new CleDuDestinataireJpa();
        ligne.id = id;
        ligne.etablissement = enregistree.etablissement().code();
        ligne.empreinte = cle.empreinte().valeur();
        ligne.algorithme = cle.algorithme();
        ligne.bits = cle.bits();
        ligne.armure = cle.armure();
        ligne.enregistreePar = enregistree.enregistreePar();
        ligne.enregistreeA = enregistree.enregistreeA();
        return ligne;
    }

    CleEnregistree versDomaine() {
        return new CleEnregistree(new IdentifiantEtablissement(etablissement),
                new CleDuDestinataire(new EmpreinteDeCle(empreinte), algorithme, bits, armure), enregistreePar,
                enregistreeA);
    }

    @Override
    public UUID getId() {
        return id;
    }
}
