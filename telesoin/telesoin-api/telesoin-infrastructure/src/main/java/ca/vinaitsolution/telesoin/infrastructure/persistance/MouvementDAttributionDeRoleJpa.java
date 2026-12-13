package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.identite.IdentifiantRole;
import ca.vinaitsolution.telesoin.domain.identite.MouvementDAttribution;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/** Un mouvement du registre des attributions de rôles (Liquibase 057; FONC-T05), en ajout seul. */
@Entity
@Immutable
@Table(name = "attribution_role_mouvement")
public class MouvementDAttributionDeRoleJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "id")
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "role_id", nullable = false)
    private UUID role;

    @Column(name = "compte", length = 128, nullable = false)
    private String compte;

    @Column(name = "attribution", nullable = false)
    private boolean attribution;

    @Column(name = "signe_par", length = 128, nullable = false)
    private String signePar;

    @Column(name = "signe_a", nullable = false)
    private Instant signeA;

    protected MouvementDAttributionDeRoleJpa() {
    }

    static MouvementDAttributionDeRoleJpa de(UUID identifiant, IdentifiantEtablissement etablissement,
                                             MouvementDAttribution mouvement) {
        MouvementDAttributionDeRoleJpa ligne = new MouvementDAttributionDeRoleJpa();
        ligne.identifiant = identifiant;
        ligne.etablissement = etablissement.code();
        ligne.role = mouvement.role().valeur();
        ligne.compte = mouvement.compte();
        ligne.attribution = mouvement.attribution();
        ligne.signePar = mouvement.signature().par();
        ligne.signeA = mouvement.signature().le();
        return ligne;
    }

    MouvementDAttribution versDomaine() {
        return new MouvementDAttribution(new IdentifiantRole(role), compte, attribution,
                new SignatureDeVersion(signePar, signeA));
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
