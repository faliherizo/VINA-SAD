package ca.vinaitsolution.telesoin.domain.bdd.identite;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.identite.CatalogueDesPermissions;
import ca.vinaitsolution.telesoin.domain.identite.IdentifiantRole;
import ca.vinaitsolution.telesoin.domain.identite.IncompatibiliteDePermissions;
import ca.vinaitsolution.telesoin.domain.identite.IncompatibiliteDePermissions.Paire;
import ca.vinaitsolution.telesoin.domain.identite.MatriceDesRoles;
import ca.vinaitsolution.telesoin.domain.identite.ModeleDeRole;
import ca.vinaitsolution.telesoin.domain.identite.RolesDEtablissement;
import ca.vinaitsolution.telesoin.domain.identite.SeparationDesTaches;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

/** Étapes de la séparation des tâches entre permissions et de la matrice des rôles (critère 18.8, US-434, ADR-0082). */
public class EtapesDeLaSeparationDesTaches {

    private static final IdentifiantEtablissement ICI = new IdentifiantEtablissement("SQ-CN");
    private static final SignatureDeVersion SIGNATURE = new SignatureDeVersion("admin", Instant.parse("2026-11-24T15:00:00Z"));
    private static final String PROPOSER = "conservation.epurations.proposer";
    private static final String APPROUVER = "conservation.epurations.approuver";
    private static final CatalogueDesPermissions CATALOGUE = CatalogueDesPermissions.depuis(CatalogueDesModules.constituer(
            List.of(DescripteurDeModule.declarer("conservation", "1", Set.of(), Set.of("conservation"), true)
                    .avecPermissions("epurations.proposer", "epurations.approuver", "calendrier.consulter"))));

    private final AtomicLong compteur = new AtomicLong();
    private RolesDEtablissement roles;
    private SeparationDesTaches separation = SeparationDesTaches.de(List.of());
    private final Set<IdentifiantRole> duTechnicien = new HashSet<>();
    private MatriceDesRoles matrice;
    private RegleMetierViolee refus;
    private boolean accepte;

    private IdentifiantRole nouvelId() {
        return new IdentifiantRole(new UUID(434, compteur.incrementAndGet()));
    }

    @Etantdonné("un établissement dont l'intervenante propose les épurations par son rôle de départ")
    public void etablissement() {
        roles = RolesDEtablissement.semer(ICI, List.of(ModeleDeRole.de(Role.ROLE_TS_INTERVENANT, "Intervenant", true,
                PROPOSER)), () -> new UUID(433, compteur.incrementAndGet()));
    }

    @Etantdonné("{string} et {string} sont déclarées incompatibles")
    public void incompatibles(String une, String autre) {
        separation = separation.declarer(declaree(une, autre), roles);
    }

    @Etantdonné("un rôle {string} qui réunit {string} et {string}")
    public void unRole(String code, String une, String autre) {
        roles = roles.creer(nouvelId(), code, "Rôle " + code, Set.of(une, autre), CATALOGUE);
    }

    @Etantdonné("un technicien détient un rôle désactivé qui approuve les épurations")
    public void roleDesactive() {
        IdentifiantRole approuve = nouvelId();
        roles = roles.creer(approuve, "APPROUVE", "Approuve", Set.of(APPROUVER), CATALOGUE).desactiver(approuve);
        duTechnicien.add(approuve);
    }

    @Quand("l'administration compose le rôle {string} avec {string} et {string}")
    public void composer(String code, String une, String autre) {
        essayer(() -> {
            IdentifiantRole id = nouvelId();
            roles = roles.creer(id, code, "Rôle " + code, Set.of(une, autre), CATALOGUE);
            separation.exigerRoleCompatible(roles.role(id));
        });
    }

    @Quand("l'administration attribue à l'intervenante un rôle qui approuve les épurations")
    public void attribuerALIntervenante() {
        IdentifiantRole approuve = nouvelId();
        roles = roles.creer(approuve, "APPROUVE", "Approuve", Set.of(APPROUVER), CATALOGUE);
        essayer(() -> separation.exigerCumulCompatible("inf.liaison",
                roles.permissionsCumulees(Set.of(Role.ROLE_TS_INTERVENANT), Set.of(approuve))));
    }

    @Quand("l'administration attribue au technicien un rôle qui propose les épurations")
    public void attribuerAuTechnicien() {
        IdentifiantRole propose = nouvelId();
        roles = roles.creer(propose, "PROPOSE", "Propose", Set.of(PROPOSER), CATALOGUE);
        duTechnicien.add(propose);
        essayer(() -> separation.exigerCumulCompatible("tech.parc",
                roles.permissionsCumulees(Set.of(Role.ROLE_TS_PARC), duTechnicien)));
    }

    @Quand("l'administration déclare incompatibles {string} et {string}")
    public void declarer(String une, String autre) {
        essayer(() -> separation = separation.declarer(declaree(une, autre), roles));
    }

    @Quand("l'administration exporte la matrice des rôles")
    public void exporter() {
        matrice = MatriceDesRoles.de(roles, CATALOGUE.composables(), separation);
    }

    @Alors("la composition est acceptée")
    public void acceptee() {
        assertThat(refus).isNull();
        assertThat(accepte).isTrue();
    }

    @Alors("la séparation des tâches refuse parce que {string}")
    public void refusee(String raison) {
        assertThat(refus).isNotNull().hasMessageContaining(raison);
    }

    @Alors("la ligne de {string} porte {string} sous {string} et cite {string}")
    public void ligne(String permission, String marque, String code, String incompatible) {
        List<String> entete = matrice.entete();
        int colonne = -1;
        for (int rang = 0; rang < entete.size(); rang++) {
            if (entete.get(rang).startsWith(code + " — ")) {
                colonne = rang;
            }
        }
        List<String> ligne = matrice.lignes().stream().filter(une -> une.get(1).equals(permission)).findFirst()
                .orElseThrow();
        assertThat(colonne).isPositive();
        assertThat(ligne.get(colonne)).isEqualTo(marque);
        assertThat(ligne.getLast()).isEqualTo(incompatible);
    }

    private static IncompatibiliteDePermissions declaree(String une, String autre) {
        return IncompatibiliteDePermissions.declarer(UUID.randomUUID(), ICI, new Paire(une, autre, "Qui propose n'approuve pas"),
                SIGNATURE, CATALOGUE);
    }

    private void essayer(Runnable geste) {
        try {
            geste.run();
            accepte = true;
        } catch (RegleMetierViolee violee) {
            refus = violee;
        }
    }
}
