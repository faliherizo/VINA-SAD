package ca.vinaitsolution.telesoin.application.cles;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.cles.CleDetruite;
import ca.vinaitsolution.telesoin.domain.cles.CleEnveloppee;
import ca.vinaitsolution.telesoin.domain.cles.ServiceDeCles;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.security.SecureRandom;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Contrat du port {@link ServiceDeCles} (ADR-0060), exécuté contre chaque implémentation — le double en mémoire et
 * l'adaptateur Azure Key Vault sur son bac à sable : même comportement observable, erreurs comprises (LSP).
 */
public abstract class ContratDuServiceDeCles {

    /** Le service à éprouver, neuf pour chaque essai ou du moins sans clé pour les établissements rendus. */
    protected abstract ServiceDeCles service();

    /** Un établissement que le service n'a encore jamais vu. */
    protected abstract IdentifiantEtablissement nouvelEtablissement();

    private static byte[] cleDeDonnees() {
        byte[] octets = new byte[32];
        new SecureRandom().nextBytes(octets);
        return octets;
    }

    @Test
    @DisplayName("envelopper crée la clé au premier usage; désenvelopper rend la clé de données")
    void allerRetour() {
        ServiceDeCles service = service();
        IdentifiantEtablissement ici = nouvelEtablissement();
        byte[] cle = cleDeDonnees();

        CleEnveloppee enveloppee = service.envelopper(ici, cle);

        assertThat(enveloppee.octets()).isNotEqualTo(cle);
        assertThat(service.desenvelopper(ici, enveloppee)).isEqualTo(cle);
    }

    @Test
    @DisplayName("une clé enveloppée pour un établissement ne se désenveloppe pas pour un autre")
    void cloisonnement() {
        ServiceDeCles service = service();
        IdentifiantEtablissement ici = nouvelEtablissement();
        IdentifiantEtablissement ailleurs = nouvelEtablissement();
        CleEnveloppee enveloppee = service.envelopper(ici, cleDeDonnees());
        service.envelopper(ailleurs, cleDeDonnees());

        assertThatThrownBy(() -> service.desenvelopper(ailleurs, enveloppee)).isInstanceOf(RegleMetierViolee.class);
    }

    @Test
    @DisplayName("après une rotation, la nouvelle version enveloppe et l'ancienne désenveloppe encore")
    void rotation() {
        ServiceDeCles service = service();
        IdentifiantEtablissement ici = nouvelEtablissement();
        byte[] avant = cleDeDonnees();
        CleEnveloppee ancienne = service.envelopper(ici, avant);

        String version = service.pivoter(ici);
        byte[] apres = cleDeDonnees();
        CleEnveloppee nouvelle = service.envelopper(ici, apres);

        assertThat(nouvelle.versionDeCle()).isEqualTo(version).isNotEqualTo(ancienne.versionDeCle());
        assertThat(service.desenvelopper(ici, ancienne)).isEqualTo(avant);
        assertThat(service.desenvelopper(ici, nouvelle)).isEqualTo(apres);
    }

    @Test
    @DisplayName("après la destruction, plus rien ne se désenveloppe, toutes versions confondues")
    void destruction() {
        ServiceDeCles service = service();
        IdentifiantEtablissement ici = nouvelEtablissement();
        CleEnveloppee ancienne = service.envelopper(ici, cleDeDonnees());
        service.pivoter(ici);
        CleEnveloppee nouvelle = service.envelopper(ici, cleDeDonnees());

        service.detruire(ici);

        assertThatThrownBy(() -> service.desenvelopper(ici, ancienne)).isInstanceOf(CleDetruite.class);
        assertThatThrownBy(() -> service.desenvelopper(ici, nouvelle)).isInstanceOf(CleDetruite.class);
    }
}
