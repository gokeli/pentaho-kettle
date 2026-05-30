/*! ******************************************************************************
 *
 * Pentaho Data Integration
 *
 * Copyright (C) 2016-2019 by Hitachi Vantara : http://www.pentaho.com
 *
 *******************************************************************************
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with
 * the License. You may obtain a copy of the License at
 *
 *    http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 ******************************************************************************/
package org.pentaho.di.core.database;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.util.Map;

import org.junit.Before;
import org.junit.Test;

/**
 * Tests for {@link SnowflakeHVDatabaseMeta}, specifically verifying the fix from
 * commit 730f0397 (BACKLOG-29127) where the warehouse value is saved and retrieved
 * as an extra option.
 */
public class SnowflakeHVDatabaseMetaTest {

  private static final String PLUGIN_ID = "SNOWFLAKEHV";
  private static final String TEST_WAREHOUSE = "MY_WAREHOUSE";
  private static final String TEST_HOSTNAME = "myaccount.snowflakecomputing.com";
  private static final String TEST_PORT = "443";
  private static final String TEST_DB = "mydb";

  private SnowflakeHVDatabaseMeta meta;

  @Before
  public void setUp() {
    meta = new SnowflakeHVDatabaseMeta();
    meta.setAccessType( DatabaseMeta.TYPE_ACCESS_NATIVE );
    meta.setPluginId( PLUGIN_ID );
    meta.setUsername( "testuser" );
    meta.setPassword( "testpass" );
  }

  /**
   * Verifies the fix from commit 730f0397: when a warehouse attribute is set on the meta,
   * calling getURL() should store the warehouse value as an extra option
   * (keyed as EXTRA_OPTION_SNOWFLAKEHV.warehouse) so that it can be properly
   * saved and retrieved by PRD's custom metadata handling.
   */
  @Test
  public void testWarehouseSavedAsExtraOption() {
    // Set the warehouse attribute on the meta (simulating what the UI dialog does)
    meta.getAttributes().setProperty( SnowflakeHVDatabaseMeta.WAREHOUSE, TEST_WAREHOUSE );

    // Call getURL which should trigger addExtraOption for warehouse
    String url = meta.getURL( TEST_HOSTNAME, TEST_PORT, TEST_DB );

    // Verify the URL is well-formed
    assertNotNull( url );
    assertTrue( "URL should start with jdbc:snowflake://", url.startsWith( "jdbc:snowflake://" ) );

    // Verify the warehouse is now stored as an extra option
    Map<String, String> extraOptions = meta.getExtraOptions();
    String extraOptKey = PLUGIN_ID + "." + SnowflakeHVDatabaseMeta.WAREHOUSE;
    assertTrue( "Extra options should contain the warehouse key: " + extraOptKey,
      extraOptions.containsKey( extraOptKey ) );
    assertEquals( "Warehouse extra option value should match the set attribute",
      TEST_WAREHOUSE, extraOptions.get( extraOptKey ) );

    // Also verify the attribute is still accessible directly
    String warehouseAttr = meta.getAttribute( SnowflakeHVDatabaseMeta.WAREHOUSE, "" );
    assertEquals( TEST_WAREHOUSE, warehouseAttr );
  }

  /**
   * Verifies that when warehouse is empty, getURL() still stores it as an extra option
   * with an empty value (no NPE or missing key).
   */
  @Test
  public void testWarehouseEmptySavedAsExtraOption() {
    // Don't set warehouse attribute — it defaults to empty
    String url = meta.getURL( TEST_HOSTNAME, TEST_PORT, TEST_DB );

    assertNotNull( url );

    Map<String, String> extraOptions = meta.getExtraOptions();
    String extraOptKey = PLUGIN_ID + "." + SnowflakeHVDatabaseMeta.WAREHOUSE;
    assertTrue( "Extra options should contain the warehouse key even when empty",
      extraOptions.containsKey( extraOptKey ) );
    assertEquals( "", extraOptions.get( extraOptKey ) );
  }

  /**
   * Verifies that after getURL(), the warehouse value does NOT appear directly
   * in the URL string (it's appended via the extra options mechanism instead).
   * This confirms the old &warehouse= param was removed per the fix.
   */
  @Test
  public void testWarehouseNotDirectlyInUrl() {
    meta.getAttributes().setProperty( SnowflakeHVDatabaseMeta.WAREHOUSE, TEST_WAREHOUSE );

    String url = meta.getURL( TEST_HOSTNAME, TEST_PORT, TEST_DB );

    // The URL returned by getURL() itself should NOT contain &warehouse=
    // because that is now handled by the extra options mechanism
    assertTrue( "URL should not contain &warehouse= directly",
      !url.contains( "&warehouse=" ) );
  }

  /**
   * Verifies that calling getURL() multiple times with different warehouse values
   * updates the extra option correctly each time.
   */
  @Test
  public void testWarehouseExtraOptionUpdatesOnSubsequentCalls() {
    meta.getAttributes().setProperty( SnowflakeHVDatabaseMeta.WAREHOUSE, "WAREHOUSE_A" );
    meta.getURL( TEST_HOSTNAME, TEST_PORT, TEST_DB );

    String extraOptKey = PLUGIN_ID + "." + SnowflakeHVDatabaseMeta.WAREHOUSE;
    assertEquals( "WAREHOUSE_A", meta.getExtraOptions().get( extraOptKey ) );

    // Update the warehouse attribute and call getURL again
    meta.getAttributes().setProperty( SnowflakeHVDatabaseMeta.WAREHOUSE, "WAREHOUSE_B" );
    meta.getURL( TEST_HOSTNAME, TEST_PORT, TEST_DB );

    assertEquals( "WAREHOUSE_B", meta.getExtraOptions().get( extraOptKey ) );
  }
}
