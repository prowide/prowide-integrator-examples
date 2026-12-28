/*
 * Copyright (c) 2026 Prowide Inc.
 * All rights reserved. This program and the accompanying materials are made available under the terms of private
 * license agreements between Prowide Inc. and its commercial customers and partners.
 */
package com.prowidesoftware.swift.samples.integrator.myformat;

import com.prowidesoftware.swift.myformat.FileFormat;
import com.prowidesoftware.swift.myformat.MappingRule;
import com.prowidesoftware.swift.myformat.MappingRuleFailureException;
import com.prowidesoftware.swift.myformat.MappingTable;
import com.prowidesoftware.swift.myformat.MyFormatEngine;
import com.prowidesoftware.swift.myformat.Transformation;
import com.prowidesoftware.swift.myformat.Transformation.Key;
import com.prowidesoftware.swift.myformat.TranslationOptions;
import com.prowidesoftware.swift.myformat.WriteMode;
import java.util.HashMap;
import java.util.Map;

/**
 * This example maps the trade a broker reports in FIX, an ExecutionReport (35=8), into the ISO 20022 securities
 * settlement instruction (sese.023) for the custodian.
 * <p>
 * The FIX message is read in the tag=value encoding, and each field is selected by its tag number. There is no data
 * dictionary, so any FIX version and any user defined tag can be mapped.
 * <p>
 * The execution report does not have the settlement data: the safekeeping account, the place of settlement and the
 * custodian of the counterparty. The application takes them from its standing settlement instructions and hands them
 * to the translation as runtime variables, which the mapping reads as {@code $name}.
 * <p>
 * The side of the trade (54) decides the direction of the settlement. A buy receives the securities against payment
 * and has the counterparty in the delivering parties; a sell delivers them and has it in the receiving parties.
 * <p>
 * A message that is not a trade, a side other than buy or sell, or a security not identified by ISIN aborts the
 * translation. The example creates one instruction per execution; when the trade is allocated or netted before the
 * settlement, map the message with the result instead.
 * <p>
 * The source ExecutionReport, showing the SOH separator as a pipe and with a line break every few fields:
 * <pre>{@code
 * 8=FIX.4.4|9=244|35=8|49=BROKER|56=CLIENT|34=215|52=20261228-10:15:30|
 * 37=ORD-778|11=CL-2026-0001|17=EXEC-2026-0001|150=F|39=2|
 * 55=SAMPLE|48=BE0123456783|22=4|54=1|38=1000|32=1000|31=52.10|
 * 151=0|14=1000|6=52.10|75=20261228|64=20261230|15=EUR|118=52150.00|120=EUR|10=248|
 * }</pre>
 * The sese.023 created from it:
 * <pre>{@code
 * <?xml version="1.0" encoding="UTF-8" ?>
 * <sese:Document xmlns:sese="urn:iso:std:iso:20022:tech:xsd:sese.023.001.11">
 *     <sese:SctiesSttlmTxInstr>
 *         <sese:TxId>EXEC-2026-0001</sese:TxId>
 *         <sese:SttlmTpAndAddtlParams>
 *             <sese:SctiesMvmntTp>RECE</sese:SctiesMvmntTp>
 *             <sese:Pmt>APMT</sese:Pmt>
 *         </sese:SttlmTpAndAddtlParams>
 *         <sese:TradDtls>
 *             <sese:TradDt>
 *                 <sese:Dt>
 *                     <sese:Dt>2026-12-28</sese:Dt>
 *                 </sese:Dt>
 *             </sese:TradDt>
 *             <sese:SttlmDt>
 *                 <sese:Dt>
 *                     <sese:Dt>2026-12-30</sese:Dt>
 *                 </sese:Dt>
 *             </sese:SttlmDt>
 *             <sese:DealPric>
 *                 <sese:Tp>
 *                     <sese:Yldd>false</sese:Yldd>
 *                 </sese:Tp>
 *                 <sese:Val>
 *                     <sese:Amt Ccy="EUR">52.10</sese:Amt>
 *                 </sese:Val>
 *             </sese:DealPric>
 *         </sese:TradDtls>
 *         <sese:FinInstrmId>
 *             <sese:ISIN>BE0123456783</sese:ISIN>
 *         </sese:FinInstrmId>
 *         <sese:QtyAndAcctDtls>
 *             <sese:SttlmQty>
 *                 <sese:Qty>
 *                     <sese:Unit>1000</sese:Unit>
 *                 </sese:Qty>
 *             </sese:SttlmQty>
 *             <sese:SfkpgAcct>
 *                 <sese:Id>12345678</sese:Id>
 *             </sese:SfkpgAcct>
 *         </sese:QtyAndAcctDtls>
 *         <sese:SttlmParams>
 *             <sese:SctiesTxTp>
 *                 <sese:Cd>TRAD</sese:Cd>
 *             </sese:SctiesTxTp>
 *         </sese:SttlmParams>
 *         <sese:DlvrgSttlmPties>
 *             <sese:Dpstry>
 *                 <sese:Id>
 *                     <sese:AnyBIC>DDDDBEBBXXX</sese:AnyBIC>
 *                 </sese:Id>
 *             </sese:Dpstry>
 *             <sese:Pty1>
 *                 <sese:Id>
 *                     <sese:AnyBIC>CCCCBEBBXXX</sese:AnyBIC>
 *                 </sese:Id>
 *             </sese:Pty1>
 *         </sese:DlvrgSttlmPties>
 *         <sese:SttlmAmt>
 *             <sese:Amt Ccy="EUR">52150.00</sese:Amt>
 *             <sese:CdtDbtInd>DBIT</sese:CdtDbtInd>
 *         </sese:SttlmAmt>
 *     </sese:SctiesSttlmTxInstr>
 * </sese:Document>
 * }</pre>
 *
 * @since 10.3.22
 */
public class Fix2MxSettlementExample {

    private static final String TX = "/Document/SctiesSttlmTxInstr/";

    public static void main(String[] args) {
        MappingTable table = mapping();

        // data that is not in the execution report, from the standing settlement instructions
        Map<String, String> variables = new HashMap<>();
        variables.put("account", "12345678");
        variables.put("placeOfSettlement", "DDDDBEBBXXX");
        variables.put("counterpartyCustodian", "CCCCBEBBXXX");
        TranslationOptions options = new TranslationOptions().variables(variables);

        String buy = execution("1", "52150.00", "248");
        System.out.println(MyFormatEngine.translate(buy, table, options).getMessage());

        String sell = execution("2", "52050.00", "248");
        System.out.println(MyFormatEngine.translate(sell, table, options).getMessage());

        // a sell short (54=5) is not in the mapping
        try {
            MyFormatEngine.translate(execution("5", "52050.00", "251"), table, options);
        } catch (MappingRuleFailureException e) {
            System.out.println("Refused: " + e.getMessage());
        }
    }

    public static MappingTable mapping() {
        MappingTable t = new MappingTable(FileFormat.FIX, FileFormat.MX);
        t.add(new MappingRule("\"sese.023.001.11\"", "mxType", WriteMode.SETUP));

        // ExecID
        t.add(new MappingRule("17", TX + "TxId"));

        // Side: an assertion ignores a missing field, CONCAT reads it as an empty text so that it is refused too
        t.add(new MappingRule(
                "CONCAT(54)",
                TX + "SttlmTpAndAddtlParams/SctiesMvmntTp",
                new Transformation(Key.failIfNotMatches, "^[12]$", "the side is not buy or sell"),
                new Transformation(Key.map, "1", "RECE", "2", "DELI")));
        t.add(new MappingRule("\"APMT\"", TX + "SttlmTpAndAddtlParams/Pmt"));

        // TradeDate, SettlDate, LastPx (a price, not a yield) and Currency
        Transformation isoDate = new Transformation(Key.formatDateTime, "yyyyMMdd", "yyyy-MM-dd");
        t.add(new MappingRule("75", TX + "TradDtls/TradDt/Dt/Dt", isoDate));
        t.add(new MappingRule("64", TX + "TradDtls/SttlmDt/Dt/Dt", isoDate));
        t.add(new MappingRule("\"false\"", TX + "TradDtls/DealPric/Tp/Yldd"));
        t.add(new MappingRule("31", TX + "TradDtls/DealPric/Val/Amt"));
        t.add(new MappingRule("15", TX + "TradDtls/DealPric/Val/Amt/@Ccy"));

        // SecurityIDSource 4 is ISIN, followed by the SecurityID
        t.add(new MappingRule(
                "CONCAT(22, \"/\", 48)",
                TX + "FinInstrmId/ISIN",
                new Transformation(Key.failIfNotMatches, "^4/[A-Z0-9]{12}$", "the security has no ISIN"),
                new Transformation(Key.removeStart, "4/")));

        // LastQty
        t.add(new MappingRule("32", TX + "QtyAndAcctDtls/SttlmQty/Qty/Unit"));
        t.add(new MappingRule("$account", TX + "QtyAndAcctDtls/SfkpgAcct/Id"));

        // MsgType 8 is an execution report, and ExecType F a trade
        t.add(new MappingRule(
                "CONCAT(35, \"/\", 150)",
                TX + "SttlmParams/SctiesTxTp/Cd",
                new Transformation(Key.failIfNotMatches, "^8/F$", "the message does not report a trade"),
                new Transformation(Key.fixed, "TRAD")));

        // the counterparty delivers what we buy, and receives what we sell
        addCounterparty(t, "1", "DlvrgSttlmPties");
        addCounterparty(t, "2", "RcvgSttlmPties");

        // NetMoney and SettlCurrency
        t.add(new MappingRule("118", TX + "SttlmAmt/Amt"));
        t.add(new MappingRule("120", TX + "SttlmAmt/Amt/@Ccy"));
        t.add(new MappingRule(
                "54", TX + "SttlmAmt/CdtDbtInd", new Transformation(Key.map, "1", "DBIT", "2", "CRDT")));
        return t;
    }

    /** Adds the rules for the settlement parties of the counterparty, which write only for the given side. */
    private static void addCounterparty(MappingTable t, String side, String parties) {
        Transformation onlyForSide = new Transformation(Key.ifMatches, "^" + side + "/.+$");
        Transformation removeSide = new Transformation(Key.removeStart, side + "/");
        t.add(new MappingRule(
                "CONCAT(54, \"/\", $placeOfSettlement)",
                TX + parties + "/Dpstry/Id/AnyBIC",
                onlyForSide,
                removeSide));
        t.add(new MappingRule(
                "CONCAT(54, \"/\", $counterpartyCustodian)",
                TX + parties + "/Pty1/Id/AnyBIC",
                onlyForSide,
                removeSide));
    }

    /** The FIX message as it travels on the session, with the SOH character as separator. */
    private static String execution(String side, String netMoney, String checkSum) {
        String message = "8=FIX.4.4|9=244|35=8|49=BROKER|56=CLIENT|34=215|52=20261228-10:15:30|"
                + "37=ORD-778|11=CL-2026-0001|17=EXEC-2026-0001|150=F|39=2|"
                + "55=SAMPLE|48=BE0123456783|22=4|54=" + side + "|38=1000|32=1000|31=52.10|"
                + "151=0|14=1000|6=52.10|75=20261228|64=20261230|15=EUR|118=" + netMoney + "|120=EUR|"
                + "10=" + checkSum + "|";
        return message.replace('|', '\u0001');
    }
}
