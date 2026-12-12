package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * L'usager n'a pas accordé la finalité qui encadre le portail (US-642, critère 16.18, ADR-0028) : ni silence, ni refus,
 * ni révocation n'ouvrent un compte. Plus strict que l'opposition qu'une finalité peut admettre ailleurs : un compte se
 * crée sur un accord consigné, jamais sur une absence de refus.
 */
public class PortailNonConsenti extends RegleMetierViolee {

    public PortailNonConsenti(String finalite) {
        super("refus.domaine.usager.portail-non-consenti",
                "L'usager n'a pas accordé la finalité « {{finalite}} » : consignez son accord avant de l'inviter au "
                        + "portail.", ParametreDeRefus.texte("finalite", finalite));
    }
}
