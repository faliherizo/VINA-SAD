package ca.vinaitsolution.telesoin.domain.analytique;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.List;

/**
 * Port de lecture agrégée des vues analytiques, pour les graphiques des tableaux de bord (critère 11.3, ADR-0139).
 *
 * <p>Comme {@link LecteurAnalytique} : la base cloisonne elle-même sur l'établissement de la session. L'adaptateur
 * rend un point par groupe, dans l'ordre des groupes, et jamais plus de {@link RequeteDeGraphique#lignesALire()}.
 */
public interface AgregateurAnalytique {

    List<PointDeGraphique> agreger(IdentifiantEtablissement etablissement, RequeteDeGraphique requete);
}
