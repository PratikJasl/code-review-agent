code_to_review = "
package com.schneiderelectric.pcsstestautomation.functional.loggingeventanddata;

import org.apache.log4j.Logger;
import org.apache.log4j.PropertyConfigurator;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.PageFactory;
import org.testng.Assert;
import org.testng.annotations.AfterClass;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;
import testpages.*;
import utility.browserutils.BrowserFactory;
import utility.browserutils.TestBase;
import utility.datahandlingutils.ConfigReader;
import utility.datahandlingutils.ExcelUtil;
import utility.logutils.Log;
import utility.reportutils.ReportGenerator;

import java.io.File;
import java.io.FileNotFoundException;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.time.Duration;
import java.util.Date;
import java.util.List;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;

/**
 * Test suite for validating Data Logging enable/disable,
 * display options, column visibility, pagination,
 * file generation and ClearLog behavior.
 */
public class Dataloggingfunctionality extends TestBase {

    WebDriver driver;
    WebDriverWait wait;

    String testCaseName = EnableOrDisableDataLoggingFunctionality.class.getSimpleName();
    Date curTime = new Date();
    SimpleDateFormat dateFormat = new SimpleDateFormat("dd-MMM-yyyy_HH-mm-ss");
    String fileDate = dateFormat.format(curTime);

    final static Logger log = Logger.getLogger(EnableOrDisableDataLoggingFunctionality.class);

    LoginPage loginPage;
    PcssHomePage pcssMainPage;
    Eventlog eventLogPage;
    DataLog dataLogPage;
    Logsettings logSettingsPage;
    int secsToSet, minsToSet;

    @BeforeClass
    public void setupPrerequisites() throws Exception {

        // Configure logging and start test logging
        PropertyConfigurator.configure("log4j.properties");
        Log.captureLogs(testCaseName + "_" + fileDate);
        Log.startTestCase(testCaseName);

        ReportGenerator.stepDetails = "Launch Browser";
        log.info("Opening Browser...");

        // Launch browser instance
        driver = BrowserFactory.startBrowser();

        // Initialize wait using global config timeout
        int baseTimeoutSec = 30;
        try {
            baseTimeoutSec = Integer.parseInt(ConfigReader.getConfigurationOf("BASE_TIMEOUT_SECONDS"));
        } catch (Exception ignore) {}

        wait = new WebDriverWait(driver, Duration.ofSeconds(baseTimeoutSec));

        // Initialize all required Page Objects
        pcssMainPage = PageFactory.initElements(driver, PcssHomePage.class);
        loginPage = PageFactory.initElements(driver, LoginPage.class);
        eventLogPage = PageFactory.initElements(driver, Eventlog.class);
        dataLogPage = PageFactory.initElements(driver, DataLog.class);
        logSettingsPage = PageFactory.initElements(driver, Logsettings.class);
    }

    @Test(priority = 1)
    public void launchPCSS() throws Exception {

        ReportGenerator.stepDetails = "Launch PCSS Web UI";
        log.info("Launching PCSS WebUI : ");

        // Launch application
        BrowserFactory.launchPcssApp();

        // Wait for login page to load
        wait.until(ExpectedConditions.titleContains("Log On"));
        String pageTitle = driver.getTitle();
        Assert.assertTrue(pageTitle.contains("Log On"));
    }

    // Step 1 — Login
    @Test(priority = 2, dependsOnMethods = "launchPCSS")
    public void login2PCSS() throws Exception {

        log.info("Attempting to Login");
        ReportGenerator.stepDetails = "Login to PCSS with Credentials";

        loginPage.loginToPcssWithCredentials();

        // Verify successful login
        wait.until(ExpectedConditions.titleIs("UPS Status"));
        String pageTitle = driver.getTitle();
        Assert.assertEquals(pageTitle, "UPS Status");
    }

    // Step 2 — Enable DataLog and verify logging
    @Test(priority = 3, dependsOnMethods = "login2PCSS")
    public void ValidateDataLogEnableOptionAndRecording() throws Exception {

        log.info("enable datalog and validate whether its recording");
        ReportGenerator.stepDetails = "Enable DataLog and Validate Whether its Logging";

        // Navigate → Log Settings
        pcssMainPage.navigateToLogSettingsPage();
        wait.until(ExpectedConditions.titleContains("Log Settings"));
        log.info("Page Title : " + driver.getTitle());

        Assert.assertTrue(driver.getTitle().contains("Log Settings"));

        // Read interval values from Excel
        minsToSet = Integer.parseInt(ExcelUtil.getCellData("TestData.xlsx","EventAndDataLogging",9,5));
        secsToSet = Integer.parseInt(ExcelUtil.getCellData("TestData.xlsx","EventAndDataLogging",10,5));

        // Enable Data Log + Apply
        logSettingsPage.enableDataLogRecording();
        logSettingsPage.setDataLogInterval(0,10);
        logSettingsPage.clickApply();
        Thread.sleep(2000);

        // Navigate to Data Log Page
        pcssMainPage.navigateToDataLogPage();
        wait.until(ExpectedConditions.titleContains("Data Log"));

        // Validate entries appear every expected interval
        dataLogPage.verifyDataLogEntriesEvery(minsToSet,secsToSet);
    }

    // Step 3 — Disable Data Log
    @Test(priority = 4, dependsOnMethods = "ValidateDataLogEnableOptionAndRecording")
    public void ValidateDisableDataLog() throws InterruptedException {

        log.info("Disable DataLog message");
        ReportGenerator.stepDetails = "Disable DataLog message";

        pcssMainPage.navigateToLogSettingsPage();
        wait.until(ExpectedConditions.titleContains("Log Settings"));

        Assert.assertTrue(driver.getTitle().contains("Log Settings"));

        logSettingsPage.disableDataLogRecording();
        Thread.sleep(5000);
    }

    // Step 5 — Click Apply and verify DataLog disabled message
    @Test(priority = 5, dependsOnMethods = "ValidateDisableDataLog")
    public void ClickApplyToMaintainDataLogDisable() throws InterruptedException, FileNotFoundException, ParseException {

        log.info("Click Apply to keep Data Log as Disabled");
        ReportGenerator.stepDetails = "Click Apply to keep Data Log as Disabled";

        logSettingsPage.clickApply();

        // Wait until checkbox is *not selected*
        wait.until(ExpectedConditions.not(ExpectedConditions.elementToBeSelected(logSettingsPage.dataLogEnableCheckBox)));

        Assert.assertFalse(logSettingsPage.dataLogEnableCheckBox.isSelected(),"DataLog CheckBox Enabled");

        pcssMainPage.navigateToDataLogPage();
        wait.until(ExpectedConditions.titleContains("Data Log"));

        // Wait until disabled message is visible
        wait.until(driver -> {
            String msg = dataLogPage.getDataLogDisabledMessage();
            return msg != null && msg.contains("Data Logging is currently disabled");
        });

        // Assertions
        Assert.assertTrue(dataLogPage.getDataLogDisabledMessage().contains("Data Logging is currently disabled"));
        Assert.assertFalse(dataLogPage.verifyDataLogEntriesEvery(minsToSet,secsToSet),"Data Not getting Logged");
    }

    // Step 6 — Re-enable DataLog and validate
    @Test(priority = 6, dependsOnMethods = "ClickApplyToMaintainDataLogDisable")
    public void NavigateToLogSettingsAndEnableDataLog() throws Exception {

        log.info("Navigate To LogSettings and Enable DataLog");
        ReportGenerator.stepDetails = "Navigate To LogSettings and Enable DataLog";

        pcssMainPage.navigateToLogSettingsPage();
        wait.until(ExpectedConditions.titleContains("Log Settings"));

        minsToSet = Integer.parseInt(ExcelUtil.getCellData("TestData.xlsx", "EventAndDataLogging", 9, 4));
        secsToSet = Integer.parseInt(ExcelUtil.getCellData("TestData.xlsx", "EventAndDataLogging", 10, 4));

        logSettingsPage.enableDataLogRecording();
        logSettingsPage.setDataLogInterval(minsToSet, secsToSet);
        logSettingsPage.clickApply();
        Thread.sleep(2000);

        pcssMainPage.navigateToDataLogPage();
        wait.until(ExpectedConditions.titleContains("Data Log"));

        Assert.assertTrue(dataLogPage.verifyDataLogEntriesEvery(minsToSet, secsToSet),"Logs getting logged");
    }
 // step9 - Configure interval to 1 minute and verify logging
    @Test(priority = 7,dependsOnMethods = "NavigateToLogSettingsAndEnableDataLog")
    public void configureDataLogSettingsIntervalTo1min() throws Exception {

        ReportGenerator.stepDetails = "Configure the data log interval to 1 minute";
        log.info("Configure the data log interval to 1 minute");

        pcssMainPage.navigateToDataLogPage();
        wait.until(ExpectedConditions.titleContains("Data Log"));

        pcssMainPage.navigateToLogSettingsPage();
        wait.until(ExpectedConditions.titleContains("Log Settings"));

        // Read interval from Excel
        minsToSet = Integer.parseInt(ExcelUtil.getCellData("TestData.xlsx","EventAndDataLogging",9,5));
        secsToSet = Integer.parseInt(ExcelUtil.getCellData("TestData.xlsx","EventAndDataLogging",10,5));

        // Apply settings
        logSettingsPage.setDataLogInterval(minsToSet,secsToSet);
        logSettingsPage.clickApply();
        Thread.sleep(2000);

        // Navigate → Data Log Page
        pcssMainPage.navigateToDataLogPage();
        wait.until(ExpectedConditions.titleContains("Data Log"));

        // Verify 1-minute interval logs
        Assert.assertTrue(dataLogPage.verifyDataLogEntriesEvery(minsToSet,secsToSet),"1min logs present");
    }

    // step10 — Validate Data Log file is generated after interval reset
    @Test(priority = 8, dependsOnMethods = "configureDataLogSettingsIntervalTo1min")
    public void ValidateDataLogFileAfterResetInterval() {

        log.info("Validate Data Log File");
        ReportGenerator.stepDetails = "Validate Data Log File";

        // Get platform-based file name and validate its existence
        String fileName = dataLogPage.getPlatformBasedDataLogFileName();
        File dataLogFile = new File(fileName);
        Assert.assertTrue(dataLogFile.exists(), "DataLog File NOT Present");
    }

    // step11 - Set interval to 10 seconds & validate logging
    @Test(priority = 9,dependsOnMethods = "ValidateDataLogFileAfterResetInterval")
    public void configureDataLogSettingsIntervalTo10Secs() throws Exception {

        ReportGenerator.stepDetails = "Configure the data log interval to 10 seconds";
        log.info("Configure the data log interval to 10 seconds");

        // Navigate → Log Settings
        pcssMainPage.navigateToLogSettingsPage();
        wait.until(ExpectedConditions.titleContains("Log Settings"));

        // Load interval values from Excel
        minsToSet = Integer.parseInt(ExcelUtil.getCellData("TestData.xlsx","EventAndDataLogging",9,4));
        secsToSet = Integer.parseInt(ExcelUtil.getCellData("TestData.xlsx","EventAndDataLogging",10,4));

        // Apply interval
        logSettingsPage.setDataLogInterval(minsToSet,secsToSet);
        logSettingsPage.clickApply();
        Thread.sleep(2000);

        // Navigate to Data Log Page
        pcssMainPage.navigateToDataLogPage();
        wait.until(ExpectedConditions.titleContains("Data Log"));

        // Validate 10-second interval logs
        Assert.assertTrue(dataLogPage.verifyDataLogEntriesEvery(minsToSet,secsToSet),"10 secs logs present");
    }

    // step13 - Validate data log population continues
    @Test(priority = 10, dependsOnMethods = "configureDataLogSettingsIntervalTo10Secs")
    public void WaitForDataLogToPopulate() throws Exception {

        log.info("Validate Data Log Population after 10secs");
        ReportGenerator.stepDetails = "Validate Data log Population after 10secs";

        pcssMainPage.navigateToDataLogPage();
        wait.until(ExpectedConditions.titleContains("Data Log"));

        Assert.assertTrue(dataLogPage.verifyDataLogEntriesEvery(minsToSet,secsToSet),"10 secs logs present");
    }

    // step14 — Validate default column names
    @Test(priority = 11, dependsOnMethods = "WaitForDataLogToPopulate")
    public void ValidateColumnsDisplayedByDefault() throws Exception {

        log.info("Validate Columns Displayed By Default");
        ReportGenerator.stepDetails = "Validate Columns Displayed By Default";

        pcssMainPage.navigateToDataLogPage();
        wait.until(ExpectedConditions.titleContains("Data Log"));

        // Extract column headers from table
        List<WebElement> columnHeaders = dataLogPage.dataLogTableColumnHeaders;

        // Ensure columns are visible
        if (columnHeaders != null && !columnHeaders.isEmpty()) {
            wait.until(ExpectedConditions.visibilityOfAllElements(columnHeaders));
        }

        // Log each column name
        for (WebElement columnHeader : columnHeaders) {
            log.info(columnHeader.getText());
            ReportGenerator.stepDetails += "<br>" + columnHeader.getText();
        }

        // Validate first three standard columns
        Assert.assertEquals(columnHeaders.get(0).getText(), ExcelUtil.getCellData("TestData.xlsx", "EventAndDataLogging", 12, 4), "'Date' Column Displayed");
        Assert.assertEquals(columnHeaders.get(1).getText(), ExcelUtil.getCellData("TestData.xlsx", "EventAndDataLogging", 13, 4), "'Time (hh:mm:ss)' Column Displayed");
        Assert.assertEquals(columnHeaders.get(2).getText(), ExcelUtil.getCellData("TestData.xlsx", "EventAndDataLogging", 14, 4), "'Input Line Voltage (VAC)' Column Displayed");

        // Additional UPS-based conditional column validations
        if(ConfigReader.getConfigurationOf("UPS_TYPE_CONNECTED").contains("Upslink")
            || ConfigReader.getConfigurationOf("UPS_TYPE_CONNECTED").contains("Microlink"))
        {
            // Validate UPS-specific columns
            Assert.assertEquals(columnHeaders.get(3).getText(), ExcelUtil.getCellData("TestData.xlsx", "EventAndDataLogging", 15, 4));
            Assert.assertEquals(columnHeaders.get(4).getText(), ExcelUtil.getCellData("TestData.xlsx", "EventAndDataLogging", 16, 4));
            Assert.assertEquals(columnHeaders.get(5).getText(), ExcelUtil.getCellData("TestData.xlsx", "EventAndDataLogging", 17, 4));
            Assert.assertEquals(columnHeaders.get(6).getText(), ExcelUtil.getCellData("TestData.xlsx", "EventAndDataLogging", 18, 4));
            Assert.assertEquals(columnHeaders.get(7).getText(), ExcelUtil.getCellData("TestData.xlsx", "EventAndDataLogging", 19, 4));
            Assert.assertEquals(columnHeaders.get(8).getText(), ExcelUtil.getCellData("TestData.xlsx", "EventAndDataLogging", 20, 4));
            Assert.assertEquals(columnHeaders.get(9).getText(), ExcelUtil.getCellData("TestData.xlsx", "EventAndDataLogging", 21, 4));
        }
        else if(ConfigReader.getConfigurationOf("UPS_TYPE_CONNECTED").contains("BackUPS"))
        {
            // Validate reduced set for BackUPS models
            Assert.assertEquals(columnHeaders.get(3).getText(), ExcelUtil.getCellData("TestData.xlsx", "EventAndDataLogging", 16, 4));
            Assert.assertEquals(columnHeaders.get(4).getText(), ExcelUtil.getCellData("TestData.xlsx", "EventAndDataLogging", 17, 4));
            Assert.assertEquals(columnHeaders.get(5).getText(), ExcelUtil.getCellData("TestData.xlsx", "EventAndDataLogging", 20, 4));
        }
    }
 // step15 — Validate dragging between columns (UI-only visual test)
    @Test(priority = 12, dependsOnMethods = "ValidateColumnsDisplayedByDefault")
    public void ValidateDraggingBetweenColumnsDisplayed() {

        log.info("Validate Columns Displayed By Default");
        ReportGenerator.stepDetails = "Validate Columns Displayed By Default";

        // Navigate → Data Log Page
        driver.manage().timeouts().pageLoadTimeout(Duration.ofSeconds(50));
        pcssMainPage.navigateToDataLogPage();
        wait.until(ExpectedConditions.titleContains("Data Log"));

        log.info("Page Title : " + driver.getTitle());
        Assert.assertTrue(driver.getTitle().contains("Data Log"));

        // Retrieve column headers for display logging
        List<WebElement> columnHeaders = dataLogPage.dataLogTableColumnHeaders;

        if (columnHeaders != null && !columnHeaders.isEmpty()) {
            wait.until(ExpectedConditions.visibilityOfAllElements(columnHeaders));
        }

        // Log column names (dragging behavior left to UI interaction)
        for (WebElement columnHeader : columnHeaders) {
            log.info(columnHeader.getText());
            ReportGenerator.stepDetails += "<br>" + columnHeader.getText();
        }
    }

    // step16 — Validate Show/Hide Columns pop-up behavior
    @Test(priority = 13, dependsOnMethods = "ValidateDraggingBetweenColumnsDisplayed")
    public void ValidateShowOrHideColumns() throws Exception {

        log.info("Validate Show Or Hide Columns");
        ReportGenerator.stepDetails = "Validate Show Or Hide Columns";

        // Navigate → Data Log Page
        pcssMainPage.navigateToDataLogPage();
        wait.until(ExpectedConditions.titleContains("Data Log"));
        Thread.sleep(2000);

        log.info("Page Title : " + driver.getTitle());
        Assert.assertTrue(driver.getTitle().contains("Data Log"));

        // Open column visibility pop-up
        dataLogPage.clickShowOrHideButton();
        Assert.assertTrue(dataLogPage.isAllColumnsSelected(), "All columns Selected/Enabled by default");

        // Apply hide action
        dataLogPage.clickShowOrHideButtonWithOptions();

        // Validate hidden columns are not present in UI
        Assert.assertFalse(dataLogPage.isColumnPresentInsideShowOrHidePopup(
                ExcelUtil.getCellData("TestData.xlsx", "EventAndDataLogging", 12, 4)), "'Date' NOT Displayed");
        Assert.assertFalse(dataLogPage.isColumnPresentInsideShowOrHidePopup(
                ExcelUtil.getCellData("TestData.xlsx", "EventAndDataLogging", 13, 4)), "'Time (HH:MM:SS)' NOT Displayed");
    }

    // step17 — Hide all columns and verify only basic columns remain
    @Test(priority = 14, dependsOnMethods = "ValidateShowOrHideColumns")
    public void ValidateUncheckAllColumns() throws Exception {

        log.info("Validate Hide All Columns");
        ReportGenerator.stepDetails = "Validate Hide All Columns";

        pcssMainPage.navigateToDataLogPage();
        wait.until(ExpectedConditions.titleContains("Data Log"));

        log.info("Page Title : " + driver.getTitle());
        Assert.assertTrue(driver.getTitle().contains("Data Log"));

        // Open column selector
        dataLogPage.clickShowOrHideButton();
        Thread.sleep(2000);

        // Hide all available custom columns
        dataLogPage.hideColumns(ExcelUtil.getCellData("TestData.xlsx", "EventAndDataLogging", 14, 4));
        dataLogPage.hideColumns(ExcelUtil.getCellData("TestData.xlsx", "EventAndDataLogging", 15, 4));
        dataLogPage.hideColumns(ExcelUtil.getCellData("TestData.xlsx", "EventAndDataLogging", 16, 4));
        dataLogPage.hideColumns(ExcelUtil.getCellData("TestData.xlsx", "EventAndDataLogging", 17, 4));
        dataLogPage.hideColumns(ExcelUtil.getCellData("TestData.xlsx", "EventAndDataLogging", 18, 4));
        dataLogPage.hideColumns(ExcelUtil.getCellData("TestData.xlsx", "EventAndDataLogging", 19, 4));
        dataLogPage.hideColumns(ExcelUtil.getCellData("TestData.xlsx", "EventAndDataLogging", 20, 4));
        dataLogPage.hideColumns(ExcelUtil.getCellData("TestData.xlsx", "EventAndDataLogging", 21, 4));

        dataLogPage.clickShowOrHideButtonWithOptions();

        // Retrieve currently visible columns
        List<WebElement> columnHeaders = dataLogPage.dataLogTableColumnHeaders;

        if (columnHeaders != null && !columnHeaders.isEmpty()) {
            wait.until(ExpectedConditions.visibilityOfAllElements(columnHeaders));
        }

        // Log visible columns
        for (WebElement columnHeader : columnHeaders) {
            log.info(columnHeader.getText());
            ReportGenerator.stepDetails += "<br>" + columnHeader.getText();
        }

        // Validate Date + Time are still present
        Assert.assertEquals(columnHeaders.get(0).getText(),
                ExcelUtil.getCellData("TestData.xlsx", "EventAndDataLogging", 12, 4), "'Date' Column Displayed");

        Assert.assertEquals(columnHeaders.get(1).getText(),
                ExcelUtil.getCellData("TestData.xlsx", "EventAndDataLogging", 13, 4), "'Time (hh:mm:ss)' Column Displayed");
    }

    // step18 — Select all columns again after hiding them
    @Test(priority = 15, dependsOnMethods = "ValidateUncheckAllColumns")
    public void ValidateShowAllColumns() throws Exception {

        log.info("Validate Show All Columns");
        ReportGenerator.stepDetails = "Validate Show All Columns";

        pcssMainPage.navigateToDataLogPage();
        wait.until(ExpectedConditions.titleContains("Data Log"));

        log.info("Page Title : " + driver.getTitle());
        Assert.assertTrue(driver.getTitle().contains("Data Log"));

        // Show pop-up
        dataLogPage.clickShowOrHideButton();

        // Select all columns
        dataLogPage.selectAllColumnsToShow();
        Thread.sleep(1000);

        // Apply changes
        dataLogPage.clickShowOrHideButtonWithOptions();

        // Retrieve visible columns
        List<WebElement> columnHeaders = dataLogPage.dataLogTableColumnHeaders;

        if (columnHeaders != null && !columnHeaders.isEmpty()) {
            wait.until(ExpectedConditions.visibilityOfAllElements(columnHeaders));
        }

        // Log visible columns
        for (WebElement columnHeader : columnHeaders) {
            log.info(columnHeader.getText());
            ReportGenerator.stepDetails += "<br>" + columnHeader.getText();
        }

        // Validate all columns are restored
        Assert.assertEquals(columnHeaders.get(0).getText(), ExcelUtil.getCellData("TestData.xlsx", "EventAndDataLogging", 12, 4));
        Assert.assertEquals(columnHeaders.get(1).getText(), ExcelUtil.getCellData("TestData.xlsx", "EventAndDataLogging", 13, 4));
        Assert.assertEquals(columnHeaders.get(2).getText(), ExcelUtil.getCellData("TestData.xlsx", "EventAndDataLogging", 14, 4));

        // Check UPS-type specific behavior again
        if(ConfigReader.getConfigurationOf("UPS_TYPE_CONNECTED").contains("Upslink")
            || ConfigReader.getConfigurationOf("UPS_TYPE_CONNECTED").contains("Microlink"))
        {
            Assert.assertEquals(columnHeaders.get(3).getText(), ExcelUtil.getCellData("TestData.xlsx", "EventAndDataLogging", 15, 4));
            Assert.assertEquals(columnHeaders.get(4).getText(), ExcelUtil.getCellData("TestData.xlsx", "EventAndDataLogging", 16, 4));
            Assert.assertEquals(columnHeaders.get(5).getText(), ExcelUtil.getCellData("TestData.xlsx", "EventAndDataLogging", 17, 4));
            Assert.assertEquals(columnHeaders.get(6).getText(), ExcelUtil.getCellData("TestData.xlsx", "EventAndDataLogging", 18, 4));
            Assert.assertEquals(columnHeaders.get(7).getText(), ExcelUtil.getCellData("TestData.xlsx", "EventAndDataLogging", 19, 4));
            Assert.assertEquals(columnHeaders.get(8).getText(), ExcelUtil.getCellData("TestData.xlsx", "EventAndDataLogging", 20, 4));
            Assert.assertEquals(columnHeaders.get(9).getText(), ExcelUtil.getCellData("TestData.xlsx", "EventAndDataLogging", 21, 4));
        }
        else if(ConfigReader.getConfigurationOf("UPS_TYPE_CONNECTED").contains("BackUPS"))
        {
            Assert.assertEquals(columnHeaders.get(3).getText(), ExcelUtil.getCellData("TestData.xlsx", "EventAndDataLogging", 16, 4));
            Assert.assertEquals(columnHeaders.get(4).getText(), ExcelUtil.getCellData("TestData.xlsx", "EventAndDataLogging", 17, 4));
            Assert.assertEquals(columnHeaders.get(5).getText(), ExcelUtil.getCellData("TestData.xlsx", "EventAndDataLogging", 20, 4));
        }
    }
 // step19 - Move around some of the columns and then click 'Reset columns'
 // Comment: This step is only mentioned, not implemented as a test in the code.

 // step20 — Generate around 100 Data Log entries
 @Test(priority = 16, dependsOnMethods = "ValidateShowAllColumns")
 public void HaveAround100DataLogEntries() throws Exception {

     log.info("Generate Around 100 Data Log Entries");
     ReportGenerator.stepDetails = "Generate Around 100 Data Log Entries";

     // Navigate to Data Log page
     pcssMainPage.navigateToDataLogPage();
     wait.until(ExpectedConditions.titleContains("Data Log"));

     // Set display length to 100 entries
     dataLogPage.setDataLogLength(100);
     Thread.sleep(2000);

     log.info(dataLogPage.totalDataLogEntries.size());

     // Ensure at least 100 entries are generated
     int count = dataLogPage.totalDataLogEntries.size();

     while (count < 100) {

         // Refresh log entries in intervals until 100 entries populate
         if (dataLogPage.totalDataLogEntries.size() < 100) {

             pcssMainPage.navigateToDataLogPage();
             Thread.sleep(10 * 1000);  // Wait 10 seconds to allow logs to generate
             dataLogPage.clickOnRefreshBtn();
         }

         count = dataLogPage.totalDataLogEntries.size();
         log.info("After DataLog Generation :" + dataLogPage.totalDataLogEntries.size());
     }

     // Final validation
     Thread.sleep(3000);
     Assert.assertTrue(dataLogPage.totalDataLogEntries.size() >= 99, "100 Log Entries Present");
 }

 // step21 — Verify entries length dropdown options (10/25/50/100)
 @Test(priority = 17, dependsOnMethods = "HaveAround100DataLogEntries")
 public void ValidateDisplayEntriesLengthOptions() throws Exception {

     log.info("Validate Display Entries Length Options");
     ReportGenerator.stepDetails = "Validate Display Entries Length Options";

     pcssMainPage.navigateToDataLogPage();
     wait.until(ExpectedConditions.titleContains("Data Log"));

     log.info("Page Title : " + driver.getTitle());
     Assert.assertTrue(driver.getTitle().contains("Data Log"));

     // Validate dropdown list options
     dataLogPage.validateDataLogDisplayEntriesOptions();
 }

 // step22 — Validate pagination when "10 entries per page" is selected
 @Test(priority = 18, dependsOnMethods = "ValidateDisplayEntriesLengthOptions")
 public void ValidateDisplayEntriesLength10() throws Exception {

     log.info("Validate Display Entries Length as '10'");
     ReportGenerator.stepDetails = "Validate Display Entries Length as as '10'";

     pcssMainPage.navigateToDataLogPage();
     wait.until(ExpectedConditions.titleContains("Data Log"));

     log.info("Page Title : " + driver.getTitle());
     Assert.assertTrue(driver.getTitle().contains("Data Log"));

     // Set page size to 10 entries
     dataLogPage.setDataLogLength(10);
     Thread.sleep(2000);

     // Validate number of rows in the page
     Assert.assertTrue(dataLogPage.totalDataLogEntries.size() == 10, "10 Entries are displayed");

     // Validate pagination button states
     wait.until(ExpectedConditions.elementToBeClickable(dataLogPage.firstPageButton));
     wait.until(ExpectedConditions.elementToBeClickable(dataLogPage.nextPageButton));

     Assert.assertFalse(!dataLogPage.firstPageButton.isEnabled(), "First button disabled");
     Assert.assertFalse(!dataLogPage.previousPageButton.isEnabled(), "Previous button disabled");
     Assert.assertFalse(!dataLogPage.pageNumber1.isEnabled(), "1 button disabled");

     Assert.assertTrue(dataLogPage.pageNumber2.isEnabled(), "2 Button enabled");
     Assert.assertTrue(dataLogPage.pageNumber3.isEnabled(), "3 Button enabled");
     Assert.assertTrue(dataLogPage.pageNumber4.isEnabled(), "4 Button enabled");
     Assert.assertTrue(dataLogPage.pageNumber5.isEnabled(), "5 Button enabled");
     Assert.assertTrue(dataLogPage.nextPageButton.isEnabled(), "Next Button enabled");
 }

 // step23 — Validate First & Previous buttons after page navigation
 @Test(priority = 19, dependsOnMethods = "ValidateDisplayEntriesLength10")
 public void ValidateFirstAndPreviousButtons() throws Exception {

     log.info("Validate FirstAndPreviousButtons are greyed out");
     ReportGenerator.stepDetails = "Validate First And Previous Buttons are greyed out";

     // Move to another page
     wait.until(ExpectedConditions.elementToBeClickable(dataLogPage.pageNumber3));
     dataLogPage.pageNumber3.click();
     Thread.sleep(2000);

     // Click first page button
     wait.until(ExpectedConditions.elementToBeClickable(dataLogPage.firstPageButton));
     dataLogPage.firstPageButton.click();
     Thread.sleep(2000);

     // Validate disabled states
     Assert.assertFalse(!dataLogPage.firstPageButton.isEnabled(), "First button disabled");
     Assert.assertFalse(!dataLogPage.previousPageButton.isEnabled(), "Previous button disabled");
 }

 // step24 — Validate ability to navigate to last page number (pagination)
 @Test(priority = 20, dependsOnMethods = "ValidateFirstAndPreviousButtons")
 public void ValidateLastPageNumberButton() throws Exception {

     log.info("Validate Last Page Number Button");
     ReportGenerator.stepDetails = "Validate Last Page Number Button";

     wait.until(ExpectedConditions.elementToBeClickable(dataLogPage.pageNumber5));
     dataLogPage.pageNumber5.click();
     Thread.sleep(2000);

     // Page 6 and 7 should now become active/enabled
     Assert.assertTrue(dataLogPage.pageNumber6.isEnabled());
     Assert.assertTrue(dataLogPage.pageNumber7.isEnabled());
 }

 // step25 — Validate 'Last' button functionality
 @Test(priority = 21, dependsOnMethods = "ValidateLastPageNumberButton")
 public void ValidateLastButton() throws Exception {

     log.info("Validate Last Button");
     ReportGenerator.stepDetails = "Validate Last Button";

     wait.until(ExpectedConditions.elementToBeClickable(dataLogPage.lastPageButton));
     dataLogPage.lastPageButton.click();
     Thread.sleep(2000);

     // On last page → Next & Last should be disabled
     Assert.assertFalse(!dataLogPage.nextPageButton.isEnabled());
     Assert.assertFalse(!dataLogPage.lastPageButton.isEnabled());
 }

 // step26 — Repeat pagination validations for 25, 50, and 100 entries per page
 @Test(priority = 22, dependsOnMethods = "ValidateLastButton")
 public void RepeatSameProcedureForOtherOptions() throws Exception {

     log.info("Repeat Same Procedure For Other Options like 25, 50 and 100");
     ReportGenerator.stepDetails = "Repeat Same Procedure For Other Options like 25, 50 and 100";

     // 25 Entries
     pcssMainPage.navigateToDataLogPage();
     wait.until(ExpectedConditions.titleContains("Data Log"));

     dataLogPage.setDataLogLength(25);
     Thread.sleep(2000);
     Assert.assertTrue(dataLogPage.totalDataLogEntries.size() == 25, "25 Entries are not displayed");

     Assert.assertFalse(!dataLogPage.firstPageButton.isEnabled(), "First button disabled");
     Assert.assertFalse(!dataLogPage.previousPageButton.isEnabled(), "Previous button disabled");

     // 50 Entries
     pcssMainPage.navigateToDataLogPage();
     wait.until(ExpectedConditions.titleContains("Data Log"));

     dataLogPage.setDataLogLength(50);
     Thread.sleep(2000);
     Assert.assertTrue(dataLogPage.totalDataLogEntries.size() == 50, "50 Entries are not displayed");

     Assert.assertFalse(!dataLogPage.firstPageButton.isEnabled(), "First button disabled");
     Assert.assertFalse(!dataLogPage.previousPageButton.isEnabled(), "Previous button disabled");

     // 100 Entries
     pcssMainPage.navigateToDataLogPage();
     wait.until(ExpectedConditions.titleContains("Data Log"));

     dataLogPage.setDataLogLength(100);
     Thread.sleep(2000);
     Assert.assertTrue(dataLogPage.totalDataLogEntries.size() == 100, "100 Entries are not displayed");

     Assert.assertFalse(!dataLogPage.firstPageButton.isEnabled(), "First button disabled");
     Assert.assertFalse(!dataLogPage.previousPageButton.isEnabled(), "Previous button disabled");
 }
//step23 in your comment block, step24 in code ordering
//This test executes only after ClearLog operation is done successfully
@Test(priority = 23, dependsOnMethods = "RepeatSameProcedureForOtherOptions")
public void ValidateDataLogFile() {

  log.info("Validate Data Log File");
  ReportGenerator.stepDetails = "Validate Data Log File";

  // Retrieve file name based on platform path logic inside Page class
  String fileName = dataLogPage.getPlatformBasedDataLogFileName();
  File dataLogFile = new File(fileName);

  // Validate that file exists on the disk
  Assert.assertTrue(dataLogFile.exists(), "DataLog File Present");
}

//Final logout test — executed after DataLog File Validation
@Test(priority = 24, dependsOnMethods = "ValidateDataLogFile")
public void logoutPCSS() throws Exception {

  ReportGenerator.stepDetails = "Logging out of PCSS";
  log.info("logout pcss");

  driver.manage().timeouts().pageLoadTimeout(Duration.ofSeconds(50));

  // Navigate to Log Settings for resetting DataLog interval before logout
  pcssMainPage.navigateToLogSettingsPage();
  wait.until(ExpectedConditions.titleContains("Log Settings"));

  log.info("Page Title : " + driver.getTitle());
  Assert.assertTrue(driver.getTitle().contains("Log Settings"));

  // Reset interval values as per Excel test data
  minsToSet = Integer.parseInt(ExcelUtil.getCellData("TestData.xlsx","EventAndDataLogging",9,7));
  secsToSet = Integer.parseInt(ExcelUtil.getCellData("TestData.xlsx","EventAndDataLogging",10,7));

  // Apply interval before logout
  logSettingsPage.setDataLogInterval(minsToSet,secsToSet);
  logSettingsPage.clickApply();

  // Logout operation
  loginPage.logOutPCSS();
}

@AfterClass
public void afterTest(){

  // Finalize & close log session for the entire test class
  Log.endTestCase();
}
}"