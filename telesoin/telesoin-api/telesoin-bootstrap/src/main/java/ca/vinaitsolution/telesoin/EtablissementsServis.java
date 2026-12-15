package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.plateforme.GardeDesModules;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import ca.vinaitsolution.telesoin.domain.tenant.Etablissement;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Les établissements qu'un ordonnanceur doit traiter : en service, et à qui le module du traitement est offert.
 *
 * <p>Un établissement sans le module est passé ici plutôt que refusé plus loin : la garde des modules lèverait un refus
 * qui arrêterait le passage, et les établissements suivants ne seraient jamais traités.
 */
@Component
public class EtablissementsServis {

    static final CleDeModule USAGER = new CleDeModule("usager");

    private final DepotEtablissements etablissements;
    private final GardeDesModules modules;

    public EtablissementsServis(DepotEtablissements etablissements, GardeDesModules modules) {
        this.etablissements = etablissements;
        this.modules = modules;
    }

    /** Les établissements en service qui offrent ce module aujourd'hui, à leur heure. */
    public List<Etablissement> offrant(CleDeModule module) {
        return etablissements.tous().stream().filter(Etablissement::actif)
                .filter(etablissement -> modules.estActif(
                        ContexteAutorisation.systeme(etablissement.identifiant()), module))
                .toList();
    }
}
