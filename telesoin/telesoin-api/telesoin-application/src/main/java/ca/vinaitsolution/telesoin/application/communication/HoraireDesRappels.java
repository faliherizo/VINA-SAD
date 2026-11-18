package ca.vinaitsolution.telesoin.application.communication;

import ca.vinaitsolution.telesoin.domain.communication.DepotReglageDesRappels;
import ca.vinaitsolution.telesoin.domain.communication.ReglageDesRappels;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;

/**
 * Le réglage des rappels qui s'applique à un établissement : le sien, ou le défaut.
 *
 * <p>Le défaut se lit au fuseau de l'établissement (DYN-05), et non à l'heure de l'Est supposée
 * pour tous : l'écran, l'envoi automatisé et le réglage lui-même partagent ici la même règle, pour
 * qu'aucun des trois ne présente un horaire que les deux autres n'appliquent pas.
 */
public class HoraireDesRappels {

    private final DepotReglageDesRappels depot;
    private final CalendrierDesEtablissements calendrier;

    public HoraireDesRappels(DepotReglageDesRappels depot, CalendrierDesEtablissements calendrier) {
        this.depot = depot;
        this.calendrier = calendrier;
    }

    /** L'absence de réglage vaut « le défaut », jamais « pas de rappels ». */
    public ReglageDesRappels enVigueur(ContexteAutorisation contexte) {
        return depot.reglageDe(contexte).orElseGet(() -> parDefaut(contexte));
    }

    ReglageDesRappels parDefaut(ContexteAutorisation contexte) {
        return ReglageDesRappels.parDefaut(contexte.etablissement(),
                calendrier.horlogeDe(contexte.etablissement()).getZone());
    }
}
