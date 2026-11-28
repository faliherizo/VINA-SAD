package ca.vinaitsolution.telesoin;

/**
 * Le certificat public d'une autorité d'essai, sans sa clé privée (détruite à la production) : il ne signe rien, il
 * sert seulement aux essais de configuration qui exigent un fichier PEM d'autorité lisible (ADR-0161). Rien de
 * secret : un certificat est public par nature.
 */
final class AutoriteDEssai {

    static final String PEM = """
            -----BEGIN CERTIFICATE-----
            MIIC2DCCAcACCQCf2Yrk2x9IRTANBgkqhkiG9w0BAQsFADAtMSswKQYDVQQDDCJB
            dXRvcml0ZSBkJ2Vzc2FpIFRlbGVzb2luIHNhbnMgY2xlMCAXDTI2MTEyODA0MTc0
            MVoYDzIxMjYxMTA0MDQxNzQxWjAtMSswKQYDVQQDDCJBdXRvcml0ZSBkJ2Vzc2Fp
            IFRlbGVzb2luIHNhbnMgY2xlMIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKC
            AQEAyCNHr3lpq9IoXLJ9acc9gHx62J123kXIr29Gj4gQ9zyt5HrHCtA1Se43hbjO
            OPTv1I4TiWrk9/+k/WhTk7MoNbJSKicXeMLnNho64xMIrUDZx8yDhmTN+gzEgm2U
            KE67xWy2R00N8btQe6HUtgU+u7v7Hfa1ieN4pKcxtukV4o045/RIT0RhDsTKNy1a
            0isPZlUhFc2Dn1U/NetEmC0gY8c4YjL+xx2wTfpmP6+tluzkXExz0IWwARgTB6bS
            r4MfDK5s7npMtz+rMXw4lQY86nc+psLLecOv+jtTi1iyFSbQ6pnI5KVb9xJrzAgC
            E6P7pbWjwVSkEzolgeUcrphfbwIDAQABMA0GCSqGSIb3DQEBCwUAA4IBAQAKbxCp
            rThoIc48YPsz/ZHntalU/FsjD0wBJbzCkNNeMlp4jjHmLO2LB+J/7Mycuji5dckF
            s6KvtrwXg8PuECuYKnKtx9TMkBdmKUGVYMTG4YFTuhUabjy/SL2dWpmJcdeACds0
            dIcFqKigmMav4OW7VXYUos9Qgkr/dkOfo59mGlkccj2OU1Xn0bEBaxx5YxNHqlWE
            T+rX/zeRp6j1RfjeKUskI/ds7khndhaeCp6xxsHzVxTLZw/V2T//qtIWnIOpsamV
            gzzgzbusnpGrHvAHnQaQd1jJDvlWCXzm9hHh2ZDNi8WJSOFxaiZiVB0bg6L2dnMC
            1yzUc9viAaWWk+mJ
            -----END CERTIFICATE-----
            """;

    private AutoriteDEssai() {
    }
}
