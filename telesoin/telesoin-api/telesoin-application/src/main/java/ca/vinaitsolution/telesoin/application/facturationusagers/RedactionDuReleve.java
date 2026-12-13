package ca.vinaitsolution.telesoin.application.facturationusagers;

/** Port : la rédaction d'un relevé dans un format (US-630, ADR-0250). Un format s'ajoute par un adaptateur. */
public interface RedactionDuReleve {

    FormatDExport format();

    DocumentExporte rediger(ReleveARediger releve);
}
