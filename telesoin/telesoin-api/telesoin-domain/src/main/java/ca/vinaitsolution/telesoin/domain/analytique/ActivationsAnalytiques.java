package ca.vinaitsolution.telesoin.domain.analytique;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;

/** Port : les mécanismes d'exploitation autonome que cet établissement a activés, aujourd'hui (ADR-0098). */
public interface ActivationsAnalytiques {

    ActivationAnalytique de(IdentifiantEtablissement etablissement);
}
