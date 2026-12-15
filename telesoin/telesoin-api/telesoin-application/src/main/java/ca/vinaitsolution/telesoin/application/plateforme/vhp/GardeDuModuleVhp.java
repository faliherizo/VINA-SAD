package ca.vinaitsolution.telesoin.application.plateforme.vhp;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.vhp.AccesVhpRefuse;
import ca.vinaitsolution.telesoin.domain.plateforme.vhp.EtatDesModulesVhp;
import ca.vinaitsolution.telesoin.domain.plateforme.vhp.EtatDuModuleVhp;
import ca.vinaitsolution.telesoin.domain.plateforme.vhp.RattachementsVhp;
import java.util.Set;

/**
 * Décide si la plateforme VHP laisse un établissement se servir de Télésoin, son module SAD (US-639, écart G-3).
 *
 * <p>Seul un établissement rattaché à un tenant est contrôlé : pour tout autre, VHP n'est pas même interrogée. Pour un
 * établissement rattaché, refus par défaut : seul un module dit actif ouvre l'accès.
 *
 * <p>Le compte d'exploitation n'est jamais refusé. C'est lui qui répare : une panne de VHP ne doit pas l'enfermer
 * dehors. La dispense ne s'élargit pas : lui seul peut attribuer son rôle ({@code GererLesComptes}).
 */
public class GardeDuModuleVhp {

    private final RattachementsVhp rattachements;
    private final EtatDesModulesVhp etats;

    public GardeDuModuleVhp(RattachementsVhp rattachements, EtatDesModulesVhp etats) {
        this.rattachements = rattachements;
        this.etats = etats;
    }

    /** VHP n'est pas branchée : aucun établissement n'est contrôlé. */
    public static GardeDuModuleVhp eteinte() {
        return new GardeDuModuleVhp(RattachementsVhp.AUCUN, locataire -> EtatDuModuleVhp.INVERIFIABLE);
    }

    /** @throws AccesVhpRefuse si le module n'est pas ouvert à l'établissement, ou ne peut être vérifié */
    public void exigerOuvert(IdentifiantEtablissement etablissement, Set<Role> roles) {
        if (roles.contains(Role.ROLE_TS_SUPER_ADMIN)) {
            return;
        }
        rattachements.locataireDe(etablissement).map(etats::etat).ifPresent(GardeDuModuleVhp::exigerActif);
    }

    private static void exigerActif(EtatDuModuleVhp etat) {
        if (etat == EtatDuModuleVhp.INACTIF) {
            throw AccesVhpRefuse.inactif();
        }
        if (etat != EtatDuModuleVhp.ACTIF) {
            throw AccesVhpRefuse.inverifiable();
        }
    }
}
