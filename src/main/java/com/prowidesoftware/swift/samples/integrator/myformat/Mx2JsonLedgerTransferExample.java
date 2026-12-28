/*
 * Copyright (c) 2026 Prowide Inc.
 * All rights reserved. This program and the accompanying materials are made available under the terms of private
 * license agreements between Prowide Inc. and its commercial customers and partners.
 */
package com.prowidesoftware.swift.samples.integrator.myformat;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonParser;
import com.prowidesoftware.swift.myformat.FileFormat;
import com.prowidesoftware.swift.myformat.MappingTable;
import com.prowidesoftware.swift.myformat.MappingTableCSVLoader;
import com.prowidesoftware.swift.myformat.MyFormatEngine;
import com.prowidesoftware.swift.myformat.TranslationOptions;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * This example maps a customer credit transfer (pacs.008) into a JSON transfer instruction for a distributed ledger
 * platform, such as a tokenised deposit platform.
 * <p>
 * The JSON structure is illustrative: there is no common format for a ledger transfer, so the target column of the
 * mapping has to be adapted to the API of the platform in use. The example ends with the JSON; sending it, and
 * signing or submitting the ledger transaction, is up to the application.
 * <p>
 * A pacs.008 has no element for the wallet addresses, the token or the network. The application resolves them, for
 * example from the accounts and the currency, and hands them to the translation as runtime variables, which the
 * mapping reads as {@code $name}.
 * <p>
 * The mapping reads a pacs.008 with a single transaction, and does not detect a message with more than one: the
 * application has to split or refuse it before the translation.
 * <p>
 * See {@link Json2MxLedgerStatusExample} for the way back, from the ledger event to the pacs.002.
 * <p>
 * The source pacs.008:
 * <pre>{@code
 * <Document xmlns="urn:iso:std:iso:20022:tech:xsd:pacs.008.001.08">
 *   <FIToFICstmrCdtTrf>
 *     <GrpHdr>
 *       <MsgId>MSG20261228001</MsgId>
 *       <CreDtTm>2026-12-28T10:00:00+00:00</CreDtTm>
 *       <NbOfTxs>1</NbOfTxs>
 *       <SttlmInf><SttlmMtd>INDA</SttlmMtd></SttlmInf>
 *     </GrpHdr>
 *     <CdtTrfTxInf>
 *       <PmtId>
 *         <InstrId>INSTR20261228001</InstrId>
 *         <EndToEndId>E2E20261228001</EndToEndId>
 *         <UETR>8a562c67-ca16-48ba-b074-65581be6f001</UETR>
 *       </PmtId>
 *       <IntrBkSttlmAmt Ccy="EUR">125000.50</IntrBkSttlmAmt>
 *       <IntrBkSttlmDt>2026-12-28</IntrBkSttlmDt>
 *       <ChrgBr>SHAR</ChrgBr>
 *       <InstgAgt><FinInstnId><BICFI>AAAABEBBXXX</BICFI></FinInstnId></InstgAgt>
 *       <InstdAgt><FinInstnId><BICFI>BBBBUS33XXX</BICFI></FinInstnId></InstdAgt>
 *       <Dbtr><Nm>ORDERING CUSTOMER</Nm></Dbtr>
 *       <DbtrAcct><Id><IBAN>BE71096123456769</IBAN></Id></DbtrAcct>
 *       <DbtrAgt><FinInstnId><BICFI>AAAABEBBXXX</BICFI></FinInstnId></DbtrAgt>
 *       <CdtrAgt><FinInstnId><BICFI>BBBBUS33XXX</BICFI></FinInstnId></CdtrAgt>
 *       <Cdtr><Nm>BENEFICIARY</Nm></Cdtr>
 *       <CdtrAcct><Id><Othr><Id>12345678</Id></Othr></Id></CdtrAcct>
 *     </CdtTrfTxInf>
 *   </FIToFICstmrCdtTrf>
 * </Document>
 * }</pre>
 * The JSON created from it:
 * <pre>{@code
 * {
 *   "transfer": {
 *     "uetr": "8a562c67-ca16-48ba-b074-65581be6f001",
 *     "endToEndId": "E2E20261228001",
 *     "amount": "125000.50",
 *     "currency": "EUR",
 *     "token": "SAMPLE-EUR",
 *     "network": "example-ledger",
 *     "from": {
 *       "name": "ORDERING CUSTOMER",
 *       "account": "BE71096123456769",
 *       "address": "0x00000000000000000000000000000000000000a1"
 *     },
 *     "to": {
 *       "name": "BENEFICIARY",
 *       "account": "12345678",
 *       "address": "0x00000000000000000000000000000000000000b2"
 *     }
 *   }
 * }
 * }</pre>
 *
 * @since 10.3.21
 */
public class Mx2JsonLedgerTransferExample {

    public static final String mapping = "Source,Transformation,Target,Mode\n"
            + "//UETR,,transfer.uetr,\n"
            + "//EndToEndId,,transfer.endToEndId,\n"
            + "//IntrBkSttlmAmt,,transfer.amount,\n"
            + "//IntrBkSttlmAmt/@Ccy,,transfer.currency,\n"
            + "$token,,transfer.token,\n"
            + "$network,,transfer.network,\n"
            + "//Dbtr/Nm,,transfer.from.name,\n"
            // an account is identified either by IBAN or by another identification, only one of the rules writes
            + "//DbtrAcct/Id/IBAN,,transfer.from.account,\n"
            + "//DbtrAcct/Id/Othr/Id,,transfer.from.account,\n"
            + "$fromAddress,,transfer.from.address,\n"
            + "//Cdtr/Nm,,transfer.to.name,\n"
            + "//CdtrAcct/Id/IBAN,,transfer.to.account,\n"
            + "//CdtrAcct/Id/Othr/Id,,transfer.to.account,\n"
            + "$toAddress,,transfer.to.address,\n";

    public static final String sample = "<Document xmlns=\"urn:iso:std:iso:20022:tech:xsd:pacs.008.001.08\">\n"
            + "  <FIToFICstmrCdtTrf>\n"
            + "    <GrpHdr>\n"
            + "      <MsgId>MSG20261228001</MsgId>\n"
            + "      <CreDtTm>2026-12-28T10:00:00+00:00</CreDtTm>\n"
            + "      <NbOfTxs>1</NbOfTxs>\n"
            + "      <SttlmInf><SttlmMtd>INDA</SttlmMtd></SttlmInf>\n"
            + "    </GrpHdr>\n"
            + "    <CdtTrfTxInf>\n"
            + "      <PmtId>\n"
            + "        <InstrId>INSTR20261228001</InstrId>\n"
            + "        <EndToEndId>E2E20261228001</EndToEndId>\n"
            + "        <UETR>8a562c67-ca16-48ba-b074-65581be6f001</UETR>\n"
            + "      </PmtId>\n"
            + "      <IntrBkSttlmAmt Ccy=\"EUR\">125000.50</IntrBkSttlmAmt>\n"
            + "      <IntrBkSttlmDt>2026-12-28</IntrBkSttlmDt>\n"
            + "      <ChrgBr>SHAR</ChrgBr>\n"
            + "      <InstgAgt><FinInstnId><BICFI>AAAABEBBXXX</BICFI></FinInstnId></InstgAgt>\n"
            + "      <InstdAgt><FinInstnId><BICFI>BBBBUS33XXX</BICFI></FinInstnId></InstdAgt>\n"
            + "      <Dbtr><Nm>ORDERING CUSTOMER</Nm></Dbtr>\n"
            + "      <DbtrAcct><Id><IBAN>BE71096123456769</IBAN></Id></DbtrAcct>\n"
            + "      <DbtrAgt><FinInstnId><BICFI>AAAABEBBXXX</BICFI></FinInstnId></DbtrAgt>\n"
            + "      <CdtrAgt><FinInstnId><BICFI>BBBBUS33XXX</BICFI></FinInstnId></CdtrAgt>\n"
            + "      <Cdtr><Nm>BENEFICIARY</Nm></Cdtr>\n"
            + "      <CdtrAcct><Id><Othr><Id>12345678</Id></Othr></Id></CdtrAcct>\n"
            + "    </CdtTrfTxInf>\n"
            + "  </FIToFICstmrCdtTrf>\n"
            + "</Document>";

    public static void main(String[] args) {
        MappingTableCSVLoader loader =
                new MappingTableCSVLoader(new ByteArrayInputStream(mapping.getBytes(StandardCharsets.UTF_8)));
        MappingTable table = loader.load("pacs008ToLedger", FileFormat.MX, FileFormat.JSON);
        if (!loader.getProblems().isEmpty()) {
            System.out.println("Problems loading the table: " + loader.getProblems());
            return;
        }

        // data that is not in the pacs.008, resolved by the application
        Map<String, String> variables = new HashMap<>();
        variables.put("token", "SAMPLE-EUR");
        variables.put("network", "example-ledger");
        variables.put("fromAddress", "0x00000000000000000000000000000000000000a1");
        variables.put("toAddress", "0x00000000000000000000000000000000000000b2");

        String json = MyFormatEngine.translate(sample, table, new TranslationOptions().variables(variables))
                .getMessage();

        // the amount is written as a JSON string, so the platform receives the exact decimal value
        System.out.println(
                new GsonBuilder().setPrettyPrinting().create().toJson(JsonParser.parseString(json)));
    }
}
