//package com.hackrx.BajajFinserv.DTOs;
//
//public class FileUploadResponse {
//}

package com.hackrx.BajajFinserv.DTOs;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class FileUploadResponse {
    private String url;          // This will be the file ID that the CLI will use
    private String filename;     // Original filename
    private String path;         // Internal path (for debugging)
}
