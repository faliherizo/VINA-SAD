package ca.vinaitsolution.telesoin.domain.assistance;

import java.util.List;

/** Le mode d'emploi, tel que la plateforme le publie. Source unique, lue par l'écran et par le guide. */
public interface DepotAide {

    List<SectionDAide> sections();
}
