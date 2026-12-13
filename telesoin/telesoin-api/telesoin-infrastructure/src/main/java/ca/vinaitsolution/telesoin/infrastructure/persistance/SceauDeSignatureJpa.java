package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.signature.DossierDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.EmpreinteDuContenu;
import ca.vinaitsolution.telesoin.domain.signature.SceauElectronique;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/** Le sceau électronique d'un acte de signature (Liquibase 134, ADR-0093), en ajout seul : un par acte. */
@Entity
@Immutable
@Table(name = "sceau_de_signature")
public class SceauDeSignatureJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "acte_de_signature")
    private UUID acteDeSignature;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "usager_id", nullable = false)
    private UUID usagerId;

    @Column(name = "fournisseur", length = 40, nullable = false)
    private String fournisseur;

    @Column(name = "empreinte", length = 64, nullable = false)
    private String empreinte;

    @Column(name = "signature")
    private String signature;

    @Column(name = "horodate", nullable = false)
    private boolean horodate;

    @Column(name = "scelle_le", nullable = false)
    private Instant scelleLe;

    protected SceauDeSignatureJpa() {
    }

    /** Le sceau du dernier acte du dossier. */
    static SceauDeSignatureJpa de(DossierDeSignature dossier, SceauElectronique sceau) {
        SceauDeSignatureJpa ligne = new SceauDeSignatureJpa();
        ligne.acteDeSignature = dossier.dernierActe().identifiant();
        ligne.etablissement = dossier.document().etablissement().code();
        ligne.usagerId = dossier.document().usager().valeur();
        ligne.fournisseur = sceau.fournisseur();
        ligne.empreinte = sceau.empreinte().hex();
        ligne.signature = sceau.signature().orElse(null);
        ligne.horodate = sceau.horodate();
        ligne.scelleLe = sceau.scelleLe();
        return ligne;
    }

    SceauElectronique versDomaine() {
        return new SceauElectronique(fournisseur, new EmpreinteDuContenu(empreinte), Optional.ofNullable(signature),
                horodate, scelleLe);
    }

    @Override
    public UUID getId() {
        return acteDeSignature;
    }
}
